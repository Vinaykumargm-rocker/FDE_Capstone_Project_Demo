package com.bookworm.payment;

/** Outcome of a gateway call: approved with a transaction id, or declined with a reason. */
public record GatewayResult(boolean approved, String transactionId, String message) {

    public static GatewayResult approved(String transactionId) {
        return new GatewayResult(true, transactionId, "Approved");
    }

    public static GatewayResult declined(String reason) {
        return new GatewayResult(false, null, reason);
    }
}
