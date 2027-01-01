package com.bookworm.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "orders")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PurchaseOrder {

    public enum Status { PENDING_PAYMENT, CONFIRMED, CANCELLED }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Optimistic lock: stops one order from being paid twice by concurrent requests. */
    @Version
    private Long version;

    @ManyToOne(optional = false)
    private User user;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Status status;

    @Column(length = 500)
    private String shippingAddress;

    @Column(precision = 10, scale = 2)
    private BigDecimal subtotal;
    @Column(precision = 10, scale = 2)
    private BigDecimal tax;
    @Column(precision = 10, scale = 2)
    private BigDecimal deliveryCharge;

    private String couponCode;
    @Column(precision = 10, scale = 2)
    private BigDecimal couponDiscount;

    private int pointsRedeemed;
    @Column(precision = 10, scale = 2)
    private BigDecimal pointsDiscount;
    private int pointsEarned;

    @Column(precision = 10, scale = 2)
    private BigDecimal total;

    private Instant createdAt;
    /** Set when payment succeeds; the 48-hour cancellation window starts here. */
    private Instant paidAt;
    private Instant cancelledAt;

    @OneToMany(mappedBy = "order", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private List<OrderItem> items = new ArrayList<>();
}
