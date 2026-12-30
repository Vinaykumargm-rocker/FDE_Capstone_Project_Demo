package com.bookworm.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/** A customer return of one or more physical books of a delivered order. Amounts are fixed at creation. */
@Entity
@Table(name = "order_return")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class OrderReturn {

    public enum Status { REQUESTED, PICKED_UP, IN_TRANSIT, RECEIVED, REFUND_FAILED, REFUNDED }

    public enum Reason { DAMAGED, WRONG_ITEM, NOT_AS_DESCRIBED, CHANGED_MIND }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    private PurchaseOrder order;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Status status;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Reason reason;

    @Column(name = "customer_comment", length = 200)
    private String comment;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal refundAmount;

    private int pointsRestored;

    private int pointsReversed;

    private String refundReference;

    private int refundAttempts;

    @Column(length = 500)
    private String lastRefundError;

    private Instant createdAt;
    private Instant receivedAt;
    private Instant refundedAt;

    @OneToMany(mappedBy = "orderReturn", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private List<ReturnItem> items = new ArrayList<>();
}
