package com.bookworm.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.Set;

@Entity
@org.hibernate.annotations.Check(constraints = "stock >= 0")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Book {

    public enum Format { PAPERBACK, HARDCOVER, EBOOK }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Optimistic lock: two buyers racing for the last copy cannot both succeed. */
    @Version
    private Long version;

    @Column(nullable = false)
    private String title;

    @Column(length = 1000)
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(name = "book_format", nullable = false)
    private Format format;

    @Column(nullable = false)
    private String language;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal price;

    private String publisher;

    private String coverUrl;

    @Builder.Default
    private double rating = 0;

    @Builder.Default
    private int copiesSold = 0;

    @Builder.Default
    private int stock = 0;

    /** Days needed to deliver; used to compute the tentative delivery date. */
    @Builder.Default
    private int deliveryDays = 5;

    @Builder.Default
    private LocalDate launchedOn = LocalDate.now();

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    private Author author;

    @ManyToMany(fetch = FetchType.EAGER)
    @JoinTable(name = "book_categories",
            joinColumns = @JoinColumn(name = "book_id"),
            inverseJoinColumns = @JoinColumn(name = "category_id"))
    @Builder.Default
    private Set<Category> categories = new HashSet<>();
}
