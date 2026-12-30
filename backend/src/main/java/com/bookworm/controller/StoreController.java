package com.bookworm.controller;

import com.bookworm.dto.StoreDtos.StorePolicies;
import com.bookworm.dto.StoreDtos.StoreResponse;
import com.bookworm.service.PricingService;
import com.bookworm.service.ReturnPolicy;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import static com.bookworm.dto.OrderDtos.CANCELLATION_WINDOW;

/** Book Worm is one store: this publishes the policies the services enforce. */
@RestController
@RequestMapping("/api/store")
@RequiredArgsConstructor
@Tag(name = "Store")
public class StoreController {

    private final ReturnPolicy returnPolicy;

    @GetMapping
    public StoreResponse getStore() {
        return new StoreResponse("Book Worm", new StorePolicies(
                PricingService.TAX_RATE.movePointRight(2), PricingService.DELIVERY_CHARGE,
                PricingService.FREE_DELIVERY_THRESHOLD, CANCELLATION_WINDOW.toHours(),
                returnPolicy.window().toDays(), false));
    }
}