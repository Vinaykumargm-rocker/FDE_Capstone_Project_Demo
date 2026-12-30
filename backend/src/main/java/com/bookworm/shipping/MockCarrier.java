package com.bookworm.shipping;

import com.bookworm.service.CarrierService;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

/**
 * Stand-in for a real carrier: on every tick all open shipments move one step (CREATED -> PACKED -> SHIPPED ->
 * OUT_FOR_DELIVERY -> DELIVERED, and for returns RETURN_REQUESTED -> ... -> RETURN_RECEIVED). Disabled by default so
 * that shipments only move when a real carrier integration (or this mock, deliberately enabled) says so:
 * {@code app.shipping.mock-carrier.enabled=true}, tick length {@code app.shipping.mock-carrier.tick-ms}.
 */
@Configuration(proxyBeanMethods = false)
@EnableScheduling
@ConditionalOnProperty(name = "app.shipping.mock-carrier.enabled", havingValue = "true")
@RequiredArgsConstructor
public class MockCarrier {

    private final CarrierService carrierService;

    @Scheduled(fixedDelayString = "${app.shipping.mock-carrier.tick-ms:30000}",
            initialDelayString = "${app.shipping.mock-carrier.tick-ms:30000}")
    public void tick() {
        carrierService.tick();
    }
}
