package com.bookworm.payment;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.Map;
import java.util.UUID;

/**
 * Stand-in for a real provider (active unless {@code app.payment.gateway} is set to something else).
 * Behaves like a sandbox: it issues transaction ids and declines well-known test instruments.
 *
 * <ul>
 *   <li>Cards ending 0002 - declined by issuer; 9995 - insufficient funds; 0069 - expired card; 0119 - processing error</li>
 *   <li>UPI ids starting with {@code fail@} - declined</li>
 *   <li>Wallet payments above Rs. 10,000 - wallet limit exceeded</li>
 * </ul>
 */
@Component
@ConditionalOnProperty(name = "app.payment.gateway", havingValue = "mock", matchIfMissing = true)
public class MockPaymentGateway implements PaymentGateway {

    static final String TXN_PREFIX = "mock_txn_";
    static final String REFUND_PREFIX = "mock_rfd_";
    private static final BigDecimal WALLET_LIMIT = new BigDecimal("10000");

    private static final Map<String, String> DECLINED_CARD_SUFFIXES = Map.of(
            "0002", "Card declined by the issuing bank",
            "9995", "Insufficient funds",
            "0069", "Card expired",
            "0119", "Processing error, please try again");

    @Override
    public GatewayResult charge(Long orderId, BigDecimal amount, PaymentInstrument instrument) {
        String reason = switch (instrument.method()) {
            case CREDIT_CARD, DEBIT_CARD -> DECLINED_CARD_SUFFIXES.get(
                    instrument.cardNumber().substring(instrument.cardNumber().length() - 4));
            case UPI -> instrument.upiId().toLowerCase().startsWith("fail@") ? "UPI transaction declined" : null;
            case WALLET -> amount.compareTo(WALLET_LIMIT) > 0 ? "Wallet limit exceeded" : null;
        };
        return reason != null ? GatewayResult.declined(reason) : GatewayResult.approved(TXN_PREFIX + UUID.randomUUID());
    }

    @Override
    public GatewayResult refund(String transactionId, BigDecimal amount) {
        if (transactionId == null || !transactionId.startsWith(TXN_PREFIX)) {
            return GatewayResult.declined("Unknown transaction " + transactionId);
        }
        return GatewayResult.approved(REFUND_PREFIX + UUID.randomUUID());
    }
}
