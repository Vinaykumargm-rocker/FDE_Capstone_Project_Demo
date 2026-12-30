package com.bookworm.service;

import com.bookworm.dto.OrderDtos.PaymentRequest;
import com.bookworm.dto.OrderDtos.PaymentResponse;
import com.bookworm.entity.Book;
import com.bookworm.entity.OrderItem;
import com.bookworm.entity.Payment;
import com.bookworm.entity.PurchaseOrder;
import com.bookworm.entity.User;
import com.bookworm.exception.BadRequestException;
import com.bookworm.exception.ConflictException;
import com.bookworm.exception.NotFoundException;
import com.bookworm.exception.PaymentDeclinedException;
import com.bookworm.payment.GatewayResult;
import com.bookworm.payment.PaymentGateway;
import com.bookworm.payment.PaymentInstrument;
import com.bookworm.repository.CartItemRepository;
import com.bookworm.repository.OrderRepository;
import com.bookworm.repository.PaymentRepository;
import com.bookworm.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.UUID;

/**
 * Validates the chosen payment instrument, charges it through the {@link PaymentGateway} and, on approval,
 * confirms the order. Card data is never stored - only the masked instrument and the gateway transaction id.
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class PaymentService {

    static final String NO_CHARGE_PREFIX = "no-charge-";

    private static final DateTimeFormatter EXPIRY_FORMAT = DateTimeFormatter.ofPattern("MM/yyyy");
    private static final String UPI_PATTERN = "^[\\w.\\-]{2,}@[A-Za-z]{2,}$";

    private final OrderRepository orderRepository;
    private final PaymentGateway paymentGateway;
    private final PaymentRepository paymentRepository;
    private final CartItemRepository cartItemRepository;
    private final UserRepository userRepository;
    private final ShipmentService shipmentService;
    private final OrderAssembler assembler;

    public PaymentResponse pay(User user, Long orderId, PaymentRequest request) {
        // Lock the order row first: a concurrent payment waits here, then finds the order already confirmed,
        // so the customer is never charged twice.
        PurchaseOrder order = orderRepository.findForPayment(orderId, user)
                .orElseThrow(() -> new NotFoundException("Order not found: " + orderId));
        if (order.getStatus() != PurchaseOrder.Status.PENDING_PAYMENT) {
            throw new ConflictException("Order is not awaiting payment");
        }
        PaymentInstrument instrument = validate(request);

        User owner = userRepository.findById(user.getId()).orElseThrow();
        if (owner.getGiftPoints() < order.getPointsRedeemed()) {
            throw new ConflictException("Gift points balance has changed; please create the order again");
        }
        for (OrderItem line : order.getItems()) {
            if (line.getBook().getStock() < line.getQuantity()) {
                throw new ConflictException("Insufficient stock for '" + line.getTitle() + "'");
            }
        }

        // An order fully covered by gift points has nothing to charge, so the gateway is skipped.
        String reference;
        boolean charged = order.getTotal().signum() > 0;
        if (!charged) {
            reference = NO_CHARGE_PREFIX + UUID.randomUUID();
        } else {
            GatewayResult result = paymentGateway.charge(order.getId(), order.getTotal(), instrument);
            if (!result.approved()) {
                throw new PaymentDeclinedException(result.message());
            }
            reference = result.transactionId();
        }

        // The card is already charged here. If anything below fails (for example a concurrent purchase took the
        // last copy, or the gift points were spent elsewhere), refund it before the failure reaches the customer.
        try {
            return confirm(owner, order, request, instrument, reference);
        } catch (RuntimeException ex) {
            if (charged) {
                compensate(order, reference);
            }
            throw ex;
        }
    }

    private PaymentResponse confirm(User owner, PurchaseOrder order, PaymentRequest request,
                                    PaymentInstrument instrument, String reference) {
        for (OrderItem line : order.getItems()) {
            Book book = line.getBook();
            book.setStock(book.getStock() - line.getQuantity());
            book.setCopiesSold(book.getCopiesSold() + line.getQuantity());
            cartItemRepository.deleteByUserAndBook(owner, book);
        }
        owner.setGiftPoints(owner.getGiftPoints() - order.getPointsRedeemed() + order.getPointsEarned());

        Instant now = Instant.now();
        order.setStatus(PurchaseOrder.Status.CONFIRMED);
        order.setPaidAt(now);
        Payment payment = paymentRepository.save(Payment.builder()
                .order(order)
                .method(request.method())
                .status(Payment.Status.SUCCESS)
                .amount(order.getTotal())
                .reference(reference)
                .maskedInstrument(instrument.masked())
                .createdAt(now)
                .build());
        shipmentService.createForward(order);
        // Flush now so version conflicts surface inside pay(), where the charge can still be refunded.
        userRepository.flush();

        return new PaymentResponse("Your purchase of the following reads is successful",
                payment.getReference(), payment.getMethod(), payment.getStatus(), payment.getAmount(),
                assembler.toResponse(order));
    }

    private void compensate(PurchaseOrder order, String reference) {
        try {
            GatewayResult refund = paymentGateway.refund(reference, order.getTotal());
            if (!refund.approved()) {
                log.error("MANUAL ACTION NEEDED: order {} charged ({}) but the automatic refund was refused: {}",
                        order.getId(), reference, refund.message());
            }
        } catch (RuntimeException refundFailure) {
            log.error("MANUAL ACTION NEEDED: order {} charged ({}) and the automatic refund failed",
                    order.getId(), reference, refundFailure);
        }
    }

    private PaymentInstrument validate(PaymentRequest request) {
        switch (request.method()) {
            case CREDIT_CARD, DEBIT_CARD -> {
                String digits = request.cardNumber() == null ? "" : request.cardNumber().replaceAll("[\\s-]", "");
                if (!digits.matches("\\d{16}") || !passesLuhn(digits)) {
                    throw new BadRequestException("Invalid card number");
                }
                if (isBlank(request.nameOnCard())) {
                    throw new BadRequestException("Name on card is required");
                }
                if (request.cvv() == null || !request.cvv().matches("\\d{3}")) {
                    throw new BadRequestException("CVV must be 3 digits");
                }
                validateExpiry(request.expiry());
                return new PaymentInstrument(request.method(), digits, request.nameOnCard().trim(), request.cvv(),
                        request.expiry().trim(), null, null);
            }
            case UPI -> {
                if (request.upiId() == null || !request.upiId().matches(UPI_PATTERN)) {
                    throw new BadRequestException("Invalid UPI id");
                }
                return new PaymentInstrument(request.method(), null, null, null, null, request.upiId(), null);
            }
            case WALLET -> {
                if (isBlank(request.walletProvider())) {
                    throw new BadRequestException("Wallet provider is required");
                }
                return new PaymentInstrument(request.method(), null, null, null, null, null,
                        request.walletProvider().trim());
            }
        }
        throw new BadRequestException("Unsupported payment method");
    }

    private void validateExpiry(String expiry) {
        if (isBlank(expiry)) {
            throw new BadRequestException("Expiry date is required (MM/yyyy)");
        }
        try {
            if (YearMonth.parse(expiry.trim(), EXPIRY_FORMAT).isBefore(YearMonth.now())) {
                throw new BadRequestException("Card has expired");
            }
        } catch (DateTimeParseException ex) {
            throw new BadRequestException("Expiry date must be in MM/yyyy format");
        }
    }

    static boolean passesLuhn(String digits) {
        int sum = 0;
        boolean doubleIt = false;
        for (int i = digits.length() - 1; i >= 0; i--) {
            int d = digits.charAt(i) - '0';
            if (doubleIt) {
                d *= 2;
                if (d > 9) {
                    d -= 9;
                }
            }
            sum += d;
            doubleIt = !doubleIt;
        }
        return sum % 10 == 0;
    }

    private static boolean isBlank(String s) {
        return s == null || s.isBlank();
    }
}
