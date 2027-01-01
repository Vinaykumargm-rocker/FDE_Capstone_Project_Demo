package com.bookworm.service;

import com.bookworm.entity.OrderReturn;
import com.bookworm.entity.Shipment;
import com.bookworm.repository.ReturnRepository;
import com.bookworm.repository.ShipmentRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * Entry point for the carrier integration - the only code that moves shipment statuses. No customer-facing endpoint
 * calls it. Deliberately not transactional: the shipment update and the refund that may follow it are separate
 * transactions, so a failed refund can never undo the receipt (stock and points are applied exactly once).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CarrierService {

    private static final List<Shipment.Status> IN_PROGRESS = List.of(Shipment.Status.CREATED, Shipment.Status.PACKED,
            Shipment.Status.SHIPPED, Shipment.Status.OUT_FOR_DELIVERY, Shipment.Status.RETURN_REQUESTED,
            Shipment.Status.RETURN_PICKED_UP, Shipment.Status.RETURN_IN_TRANSIT);

    private final ShipmentService shipmentService;
    private final ReturnService returnService;
    private final ShipmentRepository shipmentRepository;
    private final ReturnRepository returnRepository;

    /** Moves one shipment a step along its path; a freshly received return then gets its refund attempted. */
    public void advance(Long shipmentId) {
        Long receivedReturnId = shipmentService.advance(shipmentId);
        if (receivedReturnId != null) {
            returnService.attemptRefund(receivedReturnId);
        }
    }

    /** One carrier cycle: every open shipment moves a step and failed refunds are retried. */
    public void tick() {
        for (Shipment shipment : shipmentRepository.findByStatusIn(IN_PROGRESS)) {
            try {
                advance(shipment.getId());
            } catch (RuntimeException ex) {
                log.warn("Could not advance shipment {}: {}", shipment.getId(), ex.getMessage());
            }
        }
        for (OrderReturn failed : returnRepository.findByStatus(OrderReturn.Status.REFUND_FAILED)) {
            try {
                returnService.attemptRefund(failed.getId());
            } catch (RuntimeException ex) {
                log.warn("Could not retry the refund of return {}: {}", failed.getId(), ex.getMessage());
            }
        }
    }
}
