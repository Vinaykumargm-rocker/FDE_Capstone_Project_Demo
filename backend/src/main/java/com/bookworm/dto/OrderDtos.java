package com.bookworm.dto;

import com.bookworm.dto.CartDtos.PriceBreakdown;
import com.bookworm.entity.OrderItem;
import com.bookworm.entity.Payment;
import com.bookworm.entity.PurchaseOrder;
import com.bookworm.entity.Shipment;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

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
            @Size(max = 50, message = "couponCode must be at most 50 characters") String couponCode,
            boolean redeemGiftPoints) {
    }

    public record OrderItemResponse(Long bookId, String title, BigDecimal unitPrice, int quantity,
                                    LocalDate estimatedDelivery) {
        public static OrderItemResponse from(OrderItem i) {
            return new OrderItemResponse(i.getBook().getId(), i.getTitle(), i.getUnitPrice(), i.getQuantity(),
                    i.getEstimatedDelivery());
        }
    }

    /**
     * Built by {@code OrderAssembler}, which adds the shipment-dependent fields: {@code shipmentStatus} (FORWARD
     * shipment, null for ebook-only orders) and {@code returnableUntil} (delivery time + return window).
     */
    public record OrderResponse(Long id, PurchaseOrder.Status status, Instant createdAt, Instant paidAt,
                                String shippingAddress, List<OrderItemResponse> items, PriceBreakdown pricing,
                                int pointsEarned, boolean cancellable, Instant cancellableUntil,
                                boolean modifiable, Shipment.Status shipmentStatus, Instant returnableUntil) {
    }

    /** Card fields are only used for validation and are never stored; UPI/wallet fields apply to their methods. */
    public record PaymentRequest(
            @NotNull(message = "method is required") Payment.Method method,
            @Size(max = 23, message = "cardNumber is too long") String cardNumber,
            @Size(max = 100, message = "nameOnCard must be at most 100 characters") String nameOnCard,
            @Size(max = 4, message = "cvv is too long") String cvv,
            /** Format MM/yyyy. */
            @Size(max = 7, message = "expiry must be in MM/yyyy format") String expiry,
            @Size(max = 100, message = "upiId must be at most 100 characters") String upiId,
            @Size(max = 50, message = "walletProvider must be at most 50 characters") String walletProvider) {
    }

    public record PaymentResponse(String message, String paymentReference, Payment.Method method,
                                  Payment.Status paymentStatus, BigDecimal amount, OrderResponse order) {
    }
}
