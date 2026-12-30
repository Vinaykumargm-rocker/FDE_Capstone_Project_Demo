package com.bookworm.dto;

import java.math.BigDecimal;

public final class StoreDtos {

    private StoreDtos() {
    }

    public record StorePolicies(BigDecimal taxRatePercent, BigDecimal deliveryCharge,
                                BigDecimal freeDeliveryThreshold, long cancellationWindowHours,
                                long returnWindowDays, boolean ebooksReturnable) {
    }

    public record StoreResponse(String name, StorePolicies policies) {
    }
}
