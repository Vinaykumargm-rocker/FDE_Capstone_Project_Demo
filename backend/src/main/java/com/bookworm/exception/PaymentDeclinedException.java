package com.bookworm.exception;

/** The payment gateway refused the charge (e.g. card declined). Mapped to HTTP 402. */
public class PaymentDeclinedException extends RuntimeException {
    public PaymentDeclinedException(String message) {
        super(message);
    }
}
