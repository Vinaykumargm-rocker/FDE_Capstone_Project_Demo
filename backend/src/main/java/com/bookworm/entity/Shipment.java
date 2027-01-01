package com.bookworm.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

/** A parcel: either the FORWARD delivery of an order's physical books, or the RETURN of copies to the store. */
@Entity
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Shipment {

    public enum Type { FORWARD, RETURN }

    public enum Status {
        CREATED, PACKED, SHIPPED, OUT_FOR_DELIVERY, DELIVERED, CANCELLED,
        RETURN_REQUESTED, RETURN_PICKED_UP, RETURN_IN_TRANSIT, RETURN_RECEIVED;

        /** The next carrier step, or null when the shipment is in a terminal state. */
        public Status next() {
            return switch (this) {
                case CREATED -> PACKED;
                case PACKED -> SHIPPED;
                case SHIPPED -> OUT_FOR_DELIVERY;
                case OUT_FOR_DELIVERY -> DELIVERED;
                case RETURN_REQUESTED -> RETURN_PICKED_UP;
                case RETURN_PICKED_UP -> RETURN_IN_TRANSIT;
                case RETURN_IN_TRANSIT -> RETURN_RECEIVED;
                case DELIVERED, CANCELLED, RETURN_RECEIVED -> null;
            };
        }
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    private PurchaseOrder order;

    /** Set for RETURN shipments only. */
    @ManyToOne
    @JoinColumn(name = "return_id")
    private OrderReturn orderReturn;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Type type;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Status status;

    private String carrier;

    private String trackingNumber;

    private Instant createdAt;

    private Instant updatedAt;

    /** Start of the return window; set when a FORWARD shipment reaches DELIVERED. */
    private Instant deliveredAt;
}
