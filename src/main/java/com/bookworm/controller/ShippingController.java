package com.bookworm.controller;

import com.bookworm.dto.ShippingDtos.ReturnRequest;
import com.bookworm.dto.ShippingDtos.ReturnResponse;
import com.bookworm.dto.ShippingDtos.ShipmentResponse;
import com.bookworm.entity.User;
import com.bookworm.service.ReturnService;
import com.bookworm.service.ShipmentService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Shipments are read-only for customers: there is deliberately no endpoint that sets a shipment status. Only the
 * carrier integration ({@code CarrierService}) moves them.
 */
@RestController
@RequestMapping("/api/orders/{id}")
@RequiredArgsConstructor
@Tag(name = "Shipping & Returns")
public class ShippingController {

    private final ShipmentService shipmentService;
    private final ReturnService returnService;

    @GetMapping("/shipments")
    public List<ShipmentResponse> shipments(@AuthenticationPrincipal User user, @PathVariable Long id) {
        return shipmentService.list(user, id);
    }

    @GetMapping("/returns")
    public List<ReturnResponse> returns(@AuthenticationPrincipal User user, @PathVariable Long id) {
        return returnService.list(user, id);
    }

    @PostMapping("/returns")
    @ResponseStatus(HttpStatus.CREATED)
    public ReturnResponse requestReturn(@AuthenticationPrincipal User user, @PathVariable Long id,
                                        @Valid @RequestBody ReturnRequest request) {
        return returnService.create(user, id, request);
    }

    @PostMapping("/returns/{returnId}/retry-refund")
    public ReturnResponse retryReturnRefund(@AuthenticationPrincipal User user, @PathVariable Long id,
                                            @PathVariable Long returnId) {
        return returnService.retryRefund(user, id, returnId);
    }
}
