package com.bookworm.service;

import com.bookworm.dto.CartDtos.CartResponse;
import com.bookworm.dto.CartDtos.PriceBreakdown;
import com.bookworm.dto.OrderDtos.CreateOrderRequest;
import com.bookworm.dto.OrderDtos.OrderResponse;
import com.bookworm.dto.ShippingDtos.ModifyOrderRequest;
import com.bookworm.dto.ShippingDtos.OrderLineRequest;
import com.bookworm.entity.Address;
import com.bookworm.entity.Book;
import com.bookworm.entity.CartItem;
import com.bookworm.entity.OrderItem;
import com.bookworm.entity.Payment;
import com.bookworm.entity.PurchaseOrder;
import com.bookworm.entity.User;
import com.bookworm.exception.BadRequestException;
import com.bookworm.exception.ConflictException;
import com.bookworm.exception.NotFoundException;
import com.bookworm.payment.GatewayResult;
import com.bookworm.payment.PaymentGateway;
import com.bookworm.repository.AddressRepository;
import com.bookworm.repository.BookRepository;
import com.bookworm.repository.CartItemRepository;
import com.bookworm.repository.OrderRepository;
import com.bookworm.repository.PaymentRepository;
import com.bookworm.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static com.bookworm.dto.OrderDtos.CANCELLATION_WINDOW;

@Service
@RequiredArgsConstructor
@Transactional
public class OrderService {

    /** One gift point is earned for every Rs. 100 spent. */
    private static final BigDecimal POINT_UNIT = BigDecimal.valueOf(100);

    private final OrderRepository orderRepository;
    private final CartItemRepository cartItemRepository;
    private final AddressRepository addressRepository;
    private final UserRepository userRepository;
    private final PaymentRepository paymentRepository;
    private final PaymentGateway paymentGateway;
    private final PricingService pricingService;
    private final CartService cartService;
    private final BookRepository bookRepository;
    private final ShipmentService shipmentService;
    private final OrderAssembler assembler;

    /** Creates an order from the current cart. The cart is cleared only after payment succeeds. */
    public OrderResponse create(User user, CreateOrderRequest request) {
        List<CartItem> cart = cartItemRepository.findByUserOrderByIdAsc(user);
        if (cart.isEmpty()) {
            throw new BadRequestException("Cart is empty");
        }
        Address address = addressRepository.findByIdAndUser(request.addressId(), user)
                .orElseThrow(() -> new NotFoundException("Address not found: " + request.addressId()));
        for (CartItem item : cart) {
            if (item.getQuantity() > item.getBook().getStock()) {
                throw new ConflictException("Insufficient stock for '" + item.getBook().getTitle() + "'");
            }
        }

        User current = userRepository.findById(user.getId()).orElseThrow();
        PriceBreakdown price = pricingService.calculate(pricingService.subtotal(cart), request.couponCode(),
                request.redeemGiftPoints(), current.getGiftPoints());

        PurchaseOrder order = PurchaseOrder.builder()
                .user(current)
                .status(PurchaseOrder.Status.PENDING_PAYMENT)
                .shippingAddress(address.asText())
                .subtotal(price.subtotal())
                .tax(price.tax())
                .deliveryCharge(price.deliveryCharge())
                .couponCode(price.couponCode())
                .couponDiscount(price.couponDiscount())
                .pointsRedeemed(price.pointsRedeemed())
                .pointsDiscount(price.pointsDiscount())
                .pointsEarned(price.total().divide(POINT_UNIT, 0, RoundingMode.DOWN).intValue())
                .total(price.total())
                .createdAt(Instant.now())
                .build();
        for (CartItem item : cart) {
            Book book = item.getBook();
            order.getItems().add(OrderItem.builder()
                    .order(order)
                    .book(book)
                    .title(book.getTitle())
                    .unitPrice(book.getPrice())
                    .quantity(item.getQuantity())
                    .estimatedDelivery(LocalDate.now().plusDays(book.getDeliveryDays()))
                    .build());
        }
        return assembler.toResponse(orderRepository.save(order));
    }

    @Transactional(readOnly = true)
    public List<OrderResponse> history(User user) {
        return orderRepository.findByUserOrderByCreatedAtDesc(user).stream().map(assembler::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public OrderResponse get(User user, Long id) {
        return assembler.toResponse(findOwned(user, id));
    }

    /**
     * Cancels an order. Paid orders can be cancelled within 48 hours of payment; they are refunded,
     * stock is restored and gift points are adjusted.
     */
    public OrderResponse cancel(User user, Long id) {
        PurchaseOrder order = findOwned(user, id);
        switch (order.getStatus()) {
            case CANCELLED -> throw new ConflictException("Order is already cancelled");
            case PENDING_PAYMENT -> { /* nothing was charged or reserved */ }
            case CONFIRMED -> {
                if (Instant.now().isAfter(order.getPaidAt().plus(CANCELLATION_WINDOW))) {
                    throw new ConflictException("Orders can be cancelled only within 48 hours of purchase");
                }
                shipmentService.cancelForward(order);
                refund(order);
            }
        }
        order.setStatus(PurchaseOrder.Status.CANCELLED);
        order.setCancelledAt(Instant.now());
        return assembler.toResponse(order);
    }

    /**
     * Replaces address, lines, coupon and gift-point choice of an order that is still awaiting payment and re-prices
     * it. The order version is bumped, so a payment that is already running for the same order cannot commit on top
     * of the change: it fails (and its charge is refunded) while the order keeps the modified content.
     */
    public OrderResponse modify(User user, Long id, ModifyOrderRequest request) {
        PurchaseOrder order = orderRepository.findForModification(id, user)
                .orElseThrow(() -> new NotFoundException("Order not found: " + id));
        if (order.getStatus() != PurchaseOrder.Status.PENDING_PAYMENT) {
            throw new ConflictException("Only orders awaiting payment can be modified");
        }
        Address address = addressRepository.findByIdAndUser(request.addressId(), user)
                .orElseThrow(() -> new NotFoundException("Address not found: " + request.addressId()));

        Set<Long> seen = new HashSet<>();
        List<OrderItem> lines = new ArrayList<>();
        BigDecimal subtotal = BigDecimal.ZERO;
        for (OrderLineRequest requested : request.items()) {
            if (!seen.add(requested.bookId())) {
                throw new BadRequestException("Book " + requested.bookId() + " is listed more than once");
            }
            Book book = bookRepository.findById(requested.bookId())
                    .orElseThrow(() -> new NotFoundException("Book not found: " + requested.bookId()));
            if (requested.quantity() > book.getStock()) {
                throw new ConflictException("Insufficient stock for '" + book.getTitle() + "'");
            }
            subtotal = subtotal.add(book.getPrice().multiply(BigDecimal.valueOf(requested.quantity())));
            lines.add(OrderItem.builder()
                    .order(order)
                    .book(book)
                    .title(book.getTitle())
                    .unitPrice(book.getPrice())
                    .quantity(requested.quantity())
                    .estimatedDelivery(LocalDate.now().plusDays(book.getDeliveryDays()))
                    .build());
        }

        User current = userRepository.findById(user.getId()).orElseThrow();
        PriceBreakdown price = pricingService.calculate(subtotal, request.couponCode(), request.redeemGiftPoints(),
                current.getGiftPoints());

        order.setShippingAddress(address.asText());
        order.setSubtotal(price.subtotal());
        order.setTax(price.tax());
        order.setDeliveryCharge(price.deliveryCharge());
        order.setCouponCode(price.couponCode());
        order.setCouponDiscount(price.couponDiscount());
        order.setPointsRedeemed(price.pointsRedeemed());
        order.setPointsDiscount(price.pointsDiscount());
        order.setPointsEarned(price.total().divide(POINT_UNIT, 0, RoundingMode.DOWN).intValue());
        order.setTotal(price.total());
        order.getItems().clear();
        order.getItems().addAll(lines);
        return assembler.toResponse(order);
    }

    /** "Buy In Again": puts the items of a previous order back in the cart (limited by stock). */
    public CartResponse buyAgain(User user, Long id) {
        PurchaseOrder order = findOwned(user, id);
        for (OrderItem line : order.getItems()) {
            Book book = line.getBook();
            CartItem item = cartItemRepository.findByUserAndBook(user, book)
                    .orElseGet(() -> CartItem.builder().user(user).book(book).quantity(0).build());
            int quantity = Math.min(Math.min(item.getQuantity() + line.getQuantity(), CartService.MAX_QUANTITY),
                    book.getStock());
            if (quantity > 0) {
                item.setQuantity(quantity);
                cartItemRepository.save(item);
            }
        }
        return cartService.getCart(user, null, false);
    }

    PurchaseOrder findOwned(User user, Long id) {
        return orderRepository.findByIdAndUser(id, user)
                .orElseThrow(() -> new NotFoundException("Order not found: " + id));
    }

    private void refund(PurchaseOrder order) {
        // Refund through the gateway first: if it refuses, nothing else changes (the transaction rolls back).
        paymentRepository.findByOrder(order).ifPresent(p -> {
            if (p.getAmount().signum() > 0) {
                GatewayResult result = paymentGateway.refund(p.getReference(), p.getAmount());
                if (!result.approved()) {
                    throw new ConflictException("Refund failed: " + result.message());
                }
                p.setRefundReference(result.transactionId());
            }
            p.setStatus(Payment.Status.REFUNDED);
        });
        for (OrderItem line : order.getItems()) {
            Book book = line.getBook();
            book.setStock(book.getStock() + line.getQuantity());
            book.setCopiesSold(Math.max(0, book.getCopiesSold() - line.getQuantity()));
        }
        User owner = userRepository.findById(order.getUser().getId()).orElseThrow();
        owner.setGiftPoints(Math.max(0, owner.getGiftPoints() + order.getPointsRedeemed() - order.getPointsEarned()));
    }
}
