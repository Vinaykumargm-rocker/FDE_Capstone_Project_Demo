package com.bookworm.service;

import com.bookworm.dto.ShippingDtos.OrderLineRequest;
import com.bookworm.dto.ShippingDtos.ReturnRequest;
import com.bookworm.dto.ShippingDtos.ReturnResponse;
import com.bookworm.entity.Book;
import com.bookworm.entity.OrderItem;
import com.bookworm.entity.OrderReturn;
import com.bookworm.entity.Payment;
import com.bookworm.entity.PurchaseOrder;
import com.bookworm.entity.ReturnItem;
import com.bookworm.entity.Shipment;
import com.bookworm.entity.User;
import com.bookworm.exception.BadRequestException;
import com.bookworm.exception.ConflictException;
import com.bookworm.exception.NotFoundException;
import com.bookworm.payment.GatewayResult;
import com.bookworm.payment.PaymentGateway;
import com.bookworm.repository.OrderRepository;
import com.bookworm.repository.PaymentRepository;
import com.bookworm.repository.ReturnRepository;
import com.bookworm.repository.ShipmentRepository;
import com.bookworm.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Customer returns of delivered physical books. A return is created (and auto-approved - there are no roles) with its
 * refund and points amounts fixed up front. Stock and gift points change exactly once, when the carrier reports the
 * parcel received; the gateway refund is a separate, retryable step that never touches stock or points again.
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class ReturnService {

    private final OrderRepository orderRepository;
    private final ReturnRepository returnRepository;
    private final ShipmentRepository shipmentRepository;
    private final PaymentRepository paymentRepository;
    private final UserRepository userRepository;
    private final PaymentGateway paymentGateway;
    private final ReturnPolicy returnPolicy;

    public ReturnResponse create(User user, Long orderId, ReturnRequest request) {
        // Row lock: concurrent return requests for this order run one after another, so they cannot over-return.
        PurchaseOrder order = orderRepository.findForReturn(orderId, user)
                .orElseThrow(() -> new NotFoundException("Order not found: " + orderId));
        if (order.getStatus() != PurchaseOrder.Status.CONFIRMED) {
            throw new ConflictException("Only paid orders can be returned");
        }
        Shipment forward = shipmentRepository.findByOrderAndType(order, Shipment.Type.FORWARD)
                .orElseThrow(() -> new ConflictException("This order has no physical shipment, so nothing can be returned"));
        if (forward.getStatus() != Shipment.Status.DELIVERED || forward.getDeliveredAt() == null) {
            throw new ConflictException("The order has not been delivered yet");
        }
        if (Instant.now().isAfter(forward.getDeliveredAt().plus(returnPolicy.window()))) {
            throw new ConflictException("The return window of " + returnPolicy.window().toDays()
                    + " days after delivery has ended");
        }

        List<OrderReturn> earlier = returnRepository.findByOrderOrderByIdAsc(order);
        Map<Long, Integer> alreadyReturned = new HashMap<>();
        BigDecimal alreadyRefunded = BigDecimal.ZERO;
        int alreadyRestored = 0;
        int alreadyReversed = 0;
        for (OrderReturn r : earlier) {
            for (ReturnItem i : r.getItems()) {
                alreadyReturned.merge(i.getBook().getId(), i.getQuantity(), Integer::sum);
            }
            alreadyRefunded = alreadyRefunded.add(r.getRefundAmount());
            alreadyRestored += r.getPointsRestored();
            alreadyReversed += r.getPointsReversed();
        }

        Map<Long, OrderItem> lines = new HashMap<>();
        order.getItems().forEach(i -> lines.put(i.getBook().getId(), i));
        Set<Long> seen = new HashSet<>();
        BigDecimal returnedSubtotal = BigDecimal.ZERO;
        OrderReturn orderReturn = OrderReturn.builder()
                .order(order)
                .status(OrderReturn.Status.REQUESTED)
                .reason(request.reason())
                .comment(request.comment())
                .createdAt(Instant.now())
                .build();
        for (OrderLineRequest requested : request.items()) {
            if (!seen.add(requested.bookId())) {
                throw new BadRequestException("Book " + requested.bookId() + " is listed more than once");
            }
            OrderItem line = lines.get(requested.bookId());
            if (line == null) {
                throw new NotFoundException("Book " + requested.bookId() + " is not part of this order");
            }
            if (line.getBook().getFormat() == Book.Format.EBOOK) {
                throw new BadRequestException("'" + line.getTitle() + "' is an ebook and cannot be returned");
            }
            int available = line.getQuantity() - alreadyReturned.getOrDefault(requested.bookId(), 0);
            if (requested.quantity() > available) {
                throw new BadRequestException("Only " + available + " copies of '" + line.getTitle()
                        + "' can still be returned");
            }
            returnedSubtotal = returnedSubtotal.add(line.getUnitPrice().multiply(BigDecimal.valueOf(requested.quantity())));
            orderReturn.getItems().add(ReturnItem.builder()
                    .orderReturn(orderReturn).book(line.getBook()).title(line.getTitle())
                    .quantity(requested.quantity()).build());
        }

        // Does this return bring every physical copy back? Then it takes the rounding remainders.
        boolean completes = true;
        BigDecimal physicalSubtotal = BigDecimal.ZERO;
        for (OrderItem line : order.getItems()) {
            if (line.getBook().getFormat() == Book.Format.EBOOK) {
                continue;
            }
            physicalSubtotal = physicalSubtotal.add(line.getUnitPrice().multiply(BigDecimal.valueOf(line.getQuantity())));
            int returnedNow = alreadyReturned.getOrDefault(line.getBook().getId(), 0)
                    + request.items().stream().filter(r -> r.bookId().equals(line.getBook().getId()))
                    .mapToInt(OrderLineRequest::quantity).sum();
            completes &= returnedNow == line.getQuantity();
        }

        // The delivery charge is never refunded; ebooks are not refunded through returns either.
        BigDecimal pool = order.getTotal().subtract(order.getDeliveryCharge()).max(BigDecimal.ZERO)
                .multiply(physicalSubtotal).divide(order.getSubtotal(), 2, RoundingMode.HALF_UP);
        BigDecimal remaining = pool.subtract(alreadyRefunded).max(BigDecimal.ZERO);
        BigDecimal refund = completes ? remaining
                : pool.multiply(returnedSubtotal).divide(physicalSubtotal, 2, RoundingMode.HALF_UP).min(remaining);

        int restoredPool = share(order.getPointsRedeemed(), physicalSubtotal, order.getSubtotal());
        int reversedPool = share(order.getPointsEarned(), physicalSubtotal, order.getSubtotal());
        int restored = completes ? restoredPool - alreadyRestored
                : Math.min(share(restoredPool, returnedSubtotal, physicalSubtotal), restoredPool - alreadyRestored);
        int reversed = completes ? reversedPool - alreadyReversed
                : Math.min(share(reversedPool, returnedSubtotal, physicalSubtotal), reversedPool - alreadyReversed);

        orderReturn.setRefundAmount(refund);
        orderReturn.setPointsRestored(Math.max(0, restored));
        orderReturn.setPointsReversed(Math.max(0, reversed));
        returnRepository.save(orderReturn);

        Instant now = Instant.now();
        Shipment shipment = shipmentRepository.save(Shipment.builder()
                .order(order)
                .orderReturn(orderReturn)
                .type(Shipment.Type.RETURN)
                .status(Shipment.Status.RETURN_REQUESTED)
                .carrier(ShipmentService.CARRIER)
                .trackingNumber("MOCK-RET-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase())
                .createdAt(now)
                .updatedAt(now)
                .build());
        return ReturnResponse.from(orderReturn, shipment);
    }

    @Transactional(readOnly = true)
    public List<ReturnResponse> list(User user, Long orderId) {
        PurchaseOrder order = findOwnedOrder(user, orderId);
        return returnRepository.findByOrderOrderByIdAsc(order).stream()
                .map(r -> ReturnResponse.from(r, shipmentRepository.findByOrderReturnId(r.getId()).orElse(null)))
                .toList();
    }

    /** Customer-triggered retry of a failed refund. Only repeats the gateway call. */
    public ReturnResponse retryRefund(User user, Long orderId, Long returnId) {
        PurchaseOrder order = findOwnedOrder(user, orderId);
        OrderReturn locked = returnRepository.findForUpdate(returnId)
                .filter(r -> r.getOrder().getId().equals(order.getId()))
                .orElseThrow(() -> new NotFoundException("Return not found: " + returnId));
        if (locked.getStatus() != OrderReturn.Status.REFUND_FAILED && locked.getStatus() != OrderReturn.Status.RECEIVED) {
            throw new ConflictException("This return is not waiting for a refund");
        }
        refund(locked);
        return ReturnResponse.from(locked, shipmentRepository.findByOrderReturnId(returnId).orElse(null));
    }

    /**
     * Mirrors the RETURN shipment's progress onto the return. When the parcel is received the stock and gift points
     * are applied once; the id is then returned so the caller can attempt the refund in its own transaction.
     */
    public Long onShipmentProgress(Long returnId, Shipment.Status shipmentStatus) {
        OrderReturn r = returnRepository.findForUpdate(returnId)
                .orElseThrow(() -> new NotFoundException("Return not found: " + returnId));
        switch (shipmentStatus) {
            case RETURN_PICKED_UP -> r.setStatus(OrderReturn.Status.PICKED_UP);
            case RETURN_IN_TRANSIT -> r.setStatus(OrderReturn.Status.IN_TRANSIT);
            case RETURN_RECEIVED -> {
                if (r.getStatus() != OrderReturn.Status.IN_TRANSIT) {
                    return null; // already applied
                }
                applyReceipt(r);
                r.setStatus(OrderReturn.Status.RECEIVED);
                r.setReceivedAt(Instant.now());
                return r.getId();
            }
            default -> { }
        }
        return null;
    }

    /** Attempts (or retries) the gateway refund of a received return. Safe to call repeatedly. */
    public void attemptRefund(Long returnId) {
        OrderReturn r = returnRepository.findForUpdate(returnId)
                .orElseThrow(() -> new NotFoundException("Return not found: " + returnId));
        if (r.getStatus() == OrderReturn.Status.RECEIVED || r.getStatus() == OrderReturn.Status.REFUND_FAILED) {
            refund(r);
        }
    }

    /** Stock goes back on the shelf (damaged copies excepted) and gift points are settled. Runs once per return. */
    private void applyReceipt(OrderReturn r) {
        for (ReturnItem item : r.getItems()) {
            Book book = item.getBook();
            if (r.getReason() != OrderReturn.Reason.DAMAGED) {
                book.setStock(book.getStock() + item.getQuantity());
            }
            book.setCopiesSold(Math.max(0, book.getCopiesSold() - item.getQuantity()));
        }
        User owner = userRepository.findById(r.getOrder().getUser().getId()).orElseThrow();
        owner.setGiftPoints(Math.max(0, owner.getGiftPoints() + r.getPointsRestored() - r.getPointsReversed()));
    }

    /** The row is already locked and its status checked. Only the gateway and the refund fields are touched. */
    private void refund(OrderReturn r) {
        r.setRefundAttempts(r.getRefundAttempts() + 1);
        if (r.getRefundAmount().signum() == 0) {
            markRefunded(r, null);
            return;
        }
        String failure;
        try {
            Payment payment = paymentRepository.findByOrder(r.getOrder())
                    .orElseThrow(() -> new IllegalStateException("No payment recorded for order " + r.getOrder().getId()));
            GatewayResult result = paymentGateway.refund(payment.getReference(), r.getRefundAmount());
            if (result.approved()) {
                markRefunded(r, result.transactionId());
                return;
            }
            failure = result.message();
        } catch (RuntimeException ex) {
            log.error("Refund of return {} failed", r.getId(), ex);
            failure = ex.getMessage() == null ? ex.getClass().getSimpleName() : ex.getMessage();
        }
        r.setStatus(OrderReturn.Status.REFUND_FAILED);
        r.setLastRefundError(failure == null ? null : failure.substring(0, Math.min(failure.length(), 500)));
    }

    private void markRefunded(OrderReturn r, String reference) {
        r.setStatus(OrderReturn.Status.REFUNDED);
        r.setRefundReference(reference);
        r.setRefundedAt(Instant.now());
        r.setLastRefundError(null);
    }

    private PurchaseOrder findOwnedOrder(User user, Long orderId) {
        return orderRepository.findByIdAndUser(orderId, user)
                .orElseThrow(() -> new NotFoundException("Order not found: " + orderId));
    }

    /** floor(points x part / whole) */
    private static int share(int points, BigDecimal part, BigDecimal whole) {
        return BigDecimal.valueOf(points).multiply(part).divide(whole, 0, RoundingMode.DOWN).intValue();
    }
}
