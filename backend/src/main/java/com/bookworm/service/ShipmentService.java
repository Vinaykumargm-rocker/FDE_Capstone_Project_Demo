package com.bookworm.service;

import com.bookworm.dto.ShippingDtos.ShipmentResponse;
import com.bookworm.repository.OrderRepository;
import com.bookworm.entity.Book;
import com.bookworm.entity.PurchaseOrder;
import com.bookworm.entity.Shipment;
import com.bookworm.entity.User;
import com.bookworm.exception.ConflictException;
import com.bookworm.exception.NotFoundException;
import com.bookworm.repository.ShipmentRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Shipment lifecycle. Customers can only read shipments; statuses move forward only through
 * {@link #advance(Long)}, which is driven by the carrier integration ({@link CarrierService}).
 */
@Service
@RequiredArgsConstructor
@Transactional
public class ShipmentService {

    static final String CARRIER = "MOCK";

    private final ShipmentRepository shipmentRepository;
    private final ReturnService returnService;
    private final OrderRepository orderRepository;

    /** A forward shipment can still be stopped while the parcel has not left the warehouse. */
    static boolean isCancellable(Shipment forward) {
        return forward.getStatus() == Shipment.Status.CREATED || forward.getStatus() == Shipment.Status.PACKED;
    }

    /** Creates the forward shipment for the physical books of a paid order; ebook-only orders get none. */
    public void createForward(PurchaseOrder order) {
        boolean physical = order.getItems().stream().anyMatch(i -> i.getBook().getFormat() != Book.Format.EBOOK);
        if (!physical) {
            return;
        }
        Instant now = Instant.now();
        shipmentRepository.save(Shipment.builder()
                .order(order)
                .type(Shipment.Type.FORWARD)
                .status(Shipment.Status.CREATED)
                .carrier(CARRIER)
                .trackingNumber("MOCK-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase())
                .createdAt(now)
                .updatedAt(now)
                .build());
    }

    /**
     * Cancels the forward shipment together with the order. Locks the shipment row so a cancel and a carrier
     * update cannot both win; once the parcel has shipped the whole order can no longer be cancelled.
     */
    public void cancelForward(PurchaseOrder order) {
        Shipment forward = shipmentRepository.findByOrderAndType(order, Shipment.Type.FORWARD).orElse(null);
        if (forward == null) {
            return;
        }
        forward = shipmentRepository.findForUpdate(forward.getId()).orElseThrow();
        if (!isCancellable(forward)) {
            throw new ConflictException("The order has already shipped and can no longer be cancelled; "
                    + "return the items after delivery instead");
        }
        forward.setStatus(Shipment.Status.CANCELLED);
        forward.setUpdatedAt(Instant.now());
    }

    @Transactional(readOnly = true)
    public List<ShipmentResponse> list(User user, Long orderId) {
        PurchaseOrder order = orderRepository.findByIdAndUser(orderId, user)
                .orElseThrow(() -> new NotFoundException("Order not found: " + orderId));
        return shipmentRepository.findByOrderOrderByIdAsc(order).stream().map(ShipmentResponse::from).toList();
    }

    /**
     * Moves a shipment one step along its path. Returns the id of the return that has just been received (so the
     * caller can attempt its refund in a separate transaction), otherwise null.
     */
    public Long advance(Long shipmentId) {
        Shipment shipment = shipmentRepository.findForUpdate(shipmentId)
                .orElseThrow(() -> new NotFoundException("Shipment not found: " + shipmentId));
        Shipment.Status next = shipment.getStatus().next();
        if (next == null) {
            return null;
        }
        Instant now = Instant.now();
        shipment.setStatus(next);
        shipment.setUpdatedAt(now);
        if (next == Shipment.Status.DELIVERED) {
            shipment.setDeliveredAt(now);
        }
        if (shipment.getType() == Shipment.Type.RETURN) {
            return returnService.onShipmentProgress(shipment.getOrderReturn().getId(), next);
        }
        return null;
    }
}
