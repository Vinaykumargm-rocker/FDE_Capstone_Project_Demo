package com.bookworm.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

/** A customer's request for a book the store does not carry yet; an admin reviews it. */
@Entity
@Table(name = "new_book_request")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class NewBookRequest {

    public enum Status { SUBMITTED, APPROVED, REJECTED, ADDED }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    private User user;

    @Column(nullable = false, length = 200)
    private String title;

    @Column(nullable = false, length = 200)
    private String author;

    /** Normalised ISBN-10 or ISBN-13 (digits, last character may be X), or null. */
    @Column(length = 13)
    private String isbn;

    /** True only when the ISBN was found in Open Library. */
    private boolean verified;

    @Column(length = 200)
    private String verificationNote;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Status status;

    @Column(length = 500)
    private String adminNote;

    private Instant createdAt;
    private Instant updatedAt;

    @Version
    private Long version;
}
