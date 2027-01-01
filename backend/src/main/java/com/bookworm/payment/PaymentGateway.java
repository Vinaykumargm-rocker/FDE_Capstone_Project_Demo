package com.bookworm.payment;

import java.math.BigDecimal;

/**
 * Boundary to an external payment provider. The order flow depends only on this interface, so the
 * mock can be replaced by a real gateway adapter (Razorpay, Stripe, ...) without touching the services.
 */
public interface PaymentGateway {

    GatewayResult charge(Long orderId, BigDecimal amount, PaymentInstrument instrument);

    GatewayResult refund(String transactionId, BigDecimal amount);
}
