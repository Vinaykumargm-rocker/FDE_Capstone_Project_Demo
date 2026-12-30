package com.bookworm.dto;

import com.bookworm.entity.Book;
import com.bookworm.entity.OrderItem;
import com.bookworm.entity.OrderReturn;
import com.bookworm.entity.ReturnItem;
import com.bookworm.entity.Shipment;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/** Modify-order, shipment and return payloads (see docs/openapi.yaml, tag "Shipping & Returns"). */
public final class ShippingDtos {

    private ShippingDtos() {
    }

    public record OrderLineRequest(
            @NotNull(message = "bookId is required") Long bookId,
            @Min(value = 1, message = "quantity must be between 1 and 10")
            @Max(value = 10, message = "quantity must be between 1 and 10") int quantity) {
    }

    public record ModifyOrderRequest(
            @NotNull(message = "addressId is required") Long addressId,
            @NotEmpty(message = "items must not be empty") List<@Valid OrderLineRequest> items,
            @Size(max = 50, message = "couponCode must be at most 50 characters") String couponCode,
            boolean redeemGiftPoints) {
    }

    public record ReturnRequest(
            @NotEmpty(message = "items must not be empty") List<@Valid OrderLineRequest> items,
            @NotNull(message = "reason is required") OrderReturn.Reason reason,
            @Size(max = 200, message = "comment must be at most 200 characters") String comment) {
    }

    public record ReturnItemResponse(Long bookId, String title, int quantity) {
        static ReturnItemResponse from(ReturnItem i) {
            return new ReturnItemResponse(i.getBook().getId(), i.getTitle(), i.getQuantity());
        }
    }

    public record ShipmentResponse(Long id, Long orderId, Shipment.Type type, Shipment.Status status,
                                   List<ReturnItemResponse> items, String carrier, String trackingNumber,
                                   Long returnId, Instant createdAt, Instant updatedAt, Instant deliveredAt) {
        /** A FORWARD shipment carries only the physical books of its order; a RETURN shipment its returned copies. */
        public static ShipmentResponse from(Shipment s) {
            List<ReturnItemResponse> items = s.getType() == Shipment.Type.RETURN
                    ? s.getOrderReturn().getItems().stream().map(ReturnItemResponse::from).toList()
                    : s.getOrder().getItems().stream()
                            .filter(i -> i.getBook().getFormat() != Book.Format.EBOOK)
                            .map(i -> physical(i)).toList();
            return new ShipmentResponse(s.getId(), s.getOrder().getId(), s.getType(), s.getStatus(), items,
                    s.getCarrier(), s.getTrackingNumber(),
                    s.getOrderReturn() == null ? null : s.getOrderReturn().getId(),
                    s.getCreatedAt(), s.getUpdatedAt(), s.getDeliveredAt());
        }

        private static ReturnItemResponse physical(OrderItem i) {
            return new ReturnItemResponse(i.getBook().getId(), i.getTitle(), i.getQuantity());
        }
    }

    public record ReturnResponse(Long id, Long orderId, OrderReturn.Status status, OrderReturn.Reason reason,
                                 String comment, List<ReturnItemResponse> items, BigDecimal refundAmount,
                                 String refundReference, int refundAttempts, String lastRefundError,
                                 int pointsRestored, int pointsReversed, Instant createdAt, Instant refundedAt,
                                 ShipmentResponse shipment) {
        public static ReturnResponse from(OrderReturn r, Shipment shipment) {
            return new ReturnResponse(r.getId(), r.getOrder().getId(), r.getStatus(), r.getReason(), r.getComment(),
                    r.getItems().stream().map(ReturnItemResponse::from).toList(), r.getRefundAmount(),
                    r.getRefundReference(), r.getRefundAttempts(), r.getLastRefundError(), r.getPointsRestored(),
                    r.getPointsReversed(), r.getCreatedAt(), r.getRefundedAt(),
                    shipment == null ? null : ShipmentResponse.from(shipment));
        }
    }
}
