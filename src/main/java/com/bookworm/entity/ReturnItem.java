package com.bookworm.entity;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReturnItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "return_id")
    private OrderReturn orderReturn;

    @ManyToOne(optional = false)
    private Book book;

    /** Snapshot of the title at purchase time. */
    private String title;

    private int quantity;
}
