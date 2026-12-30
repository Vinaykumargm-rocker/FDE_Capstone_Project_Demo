package com.bookworm.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(uniqueConstraints = @UniqueConstraint(name = "uk_payment_order", columnNames = "order_id"))
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Payment {

    public enum Method { CREDIT_CARD, DEBIT_CARD, UPI, WALLET }

    public enum Status { SUCCESS, REFUNDED }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    private PurchaseOrder order;

    @Enumerated(EnumType.STRING)
    private Method method;

    @Enumerated(EnumType.STRING)
    private Status status;

    @Column(precision = 10, scale = 2)
    private BigDecimal amount;

    /** Gateway transaction id of the charge. */
    @Column(name = "payment_reference")
    private String reference;

    /** Gateway id of the refund, set when the order is cancelled after payment. */
    private String refundReference;

    /** Masked instrument only (e.g. **** **** **** 1111) - full card data is never stored. */
    private String maskedInstrument;

    private Instant createdAt;
}
