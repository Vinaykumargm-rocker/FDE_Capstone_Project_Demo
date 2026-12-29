package com.bookworm.dto;

import com.bookworm.dto.CartDtos.PriceBreakdown;
import com.bookworm.entity.OrderItem;
import com.bookworm.entity.Payment;
import com.bookworm.entity.PurchaseOrder;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public final class OrderDtos {

    /** Customers can cancel within this window after payment. */
    public static final Duration CANCELLATION_WINDOW = Duration.ofHours(48);

    private OrderDtos() {
    }

    public record CreateOrderRequest(
            @NotNull(message = "addressId is required") Long addressId,
            String couponCode,
            boolean redeemGiftPoints) {
    }

    public record OrderItemResponse(Long bookId, String title, BigDecimal unitPrice, int quantity,
                                    LocalDate estimatedDelivery) {
        public static OrderItemResponse from(OrderItem i) {
            return new OrderItemResponse(i.getBook().getId(), i.getTitle(), i.getUnitPrice(), i.getQuantity(),
                    i.getEstimatedDelivery());
        }
    }

    public record OrderResponse(Long id, PurchaseOrder.Status status, Instant createdAt, Instant paidAt,
                                String shippingAddress, List<OrderItemResponse> items, PriceBreakdown pricing,
                                int pointsEarned, boolean cancellable, Instant cancellableUntil) {
        public static OrderResponse from(PurchaseOrder o) {
            Instant until = o.getPaidAt() == null ? null : o.getPaidAt().plus(CANCELLATION_WINDOW);
            boolean cancellable = switch (o.getStatus()) {
                case PENDING_PAYMENT -> true;
                case CONFIRMED -> until != null && Instant.now().isBefore(until);
                case CANCELLED -> false;
            };
            PriceBreakdown pricing = new PriceBreakdown(o.getSubtotal(), o.getTax(), o.getDeliveryCharge(),
                    o.getCouponCode(), o.getCouponDiscount(), o.getPointsRedeemed(), o.getPointsDiscount(),
                    o.getTotal());
            return new OrderResponse(o.getId(), o.getStatus(), o.getCreatedAt(), o.getPaidAt(),
                    o.getShippingAddress(), o.getItems().stream().map(OrderItemResponse::from).toList(),
                    pricing, o.getPointsEarned(), cancellable, until);
        }
    }

    /** Card fields are only used for validation and are never stored; UPI/wallet fields apply to their methods. */
    public record PaymentRequest(
            @NotNull(message = "method is required") Payment.Method method,
            String cardNumber,
            String nameOnCard,
            String cvv,
            /** Format MM/yyyy. */
            String expiry,
            String upiId,
            String walletProvider) {
    }

    public record PaymentResponse(String message, String paymentReference, Payment.Method method,
                                  Payment.Status paymentStatus, BigDecimal amount, OrderResponse order) {
    }
}
