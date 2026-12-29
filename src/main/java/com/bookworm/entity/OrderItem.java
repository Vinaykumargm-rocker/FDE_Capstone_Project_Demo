package com.bookworm.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;

@Entity
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class OrderItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    private PurchaseOrder order;

    @ManyToOne(optional = false)
    private Book book;

    /** Snapshot of the book title and price at purchase time. */
    private String title;

    @Column(precision = 10, scale = 2)
    private BigDecimal unitPrice;

    private int quantity;

    private LocalDate estimatedDelivery;
}
