package com.bookworm.service;

import com.bookworm.dto.CartDtos.PriceBreakdown;
import com.bookworm.dto.OrderDtos.OrderItemResponse;
import com.bookworm.dto.OrderDtos.OrderResponse;
import com.bookworm.entity.PurchaseOrder;
import com.bookworm.entity.Shipment;
import com.bookworm.repository.ShipmentRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.Instant;

import static com.bookworm.dto.OrderDtos.CANCELLATION_WINDOW;

/** Builds {@link OrderResponse}s, including the fields that depend on the order's FORWARD shipment. */
@Component
@RequiredArgsConstructor
public class OrderAssembler {

    private final ShipmentRepository shipmentRepository;
    private final ReturnPolicy returnPolicy;

    public OrderResponse toResponse(PurchaseOrder o) {
        Shipment forward = shipmentRepository.findByOrderAndType(o, Shipment.Type.FORWARD).orElse(null);
        Instant until = o.getPaidAt() == null ? null : o.getPaidAt().plus(CANCELLATION_WINDOW);
        boolean cancellable = switch (o.getStatus()) {
            case PENDING_PAYMENT -> true;
            case CONFIRMED -> until != null && Instant.now().isBefore(until)
                    && (forward == null || ShipmentService.isCancellable(forward));
            case CANCELLED -> false;
        };
        Instant returnableUntil = forward == null || forward.getDeliveredAt() == null ? null
                : forward.getDeliveredAt().plus(returnPolicy.window());
        PriceBreakdown pricing = new PriceBreakdown(o.getSubtotal(), o.getTax(), o.getDeliveryCharge(),
                o.getCouponCode(), o.getCouponDiscount(), o.getPointsRedeemed(), o.getPointsDiscount(),
                o.getTotal());
        return new OrderResponse(o.getId(), o.getStatus(), o.getCreatedAt(), o.getPaidAt(),
                o.getShippingAddress(), o.getItems().stream().map(OrderItemResponse::from).toList(),
                pricing, o.getPointsEarned(), cancellable, until,
                o.getStatus() == PurchaseOrder.Status.PENDING_PAYMENT,
                forward == null ? null : forward.getStatus(), returnableUntil);
    }
}
