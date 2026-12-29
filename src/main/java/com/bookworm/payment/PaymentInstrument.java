package com.bookworm.payment;

import com.bookworm.entity.Payment;

/**
 * Payment details handed to the gateway. Raw card data lives only for the duration of the call
 * and is never persisted - only {@link #masked()} is stored.
 */
public record PaymentInstrument(Payment.Method method, String cardNumber, String nameOnCard, String cvv,
                                String expiry, String upiId, String walletProvider) {

    public String masked() {
        return switch (method) {
            case CREDIT_CARD, DEBIT_CARD -> "**** **** **** " + cardNumber.substring(cardNumber.length() - 4);
            case UPI -> upiId;
            case WALLET -> walletProvider;
        };
    }
}
