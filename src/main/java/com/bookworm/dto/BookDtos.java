package com.bookworm.dto;

import com.bookworm.entity.Author;
import com.bookworm.entity.Book;
import com.bookworm.entity.Category;
import com.bookworm.entity.Review;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.data.domain.Page;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public final class BookDtos {

    private BookDtos() {
    }

    public record CategoryResponse(Long id, String name) {
        public static CategoryResponse from(Category c) {
            return new CategoryResponse(c.getId(), c.getName());
        }
    }

    public record AuthorResponse(Long id, String name, String bio, String photoUrl) {
        public static AuthorResponse from(Author a) {
            return new AuthorResponse(a.getId(), a.getName(), a.getBio(), a.getPhotoUrl());
        }
    }

    /** Card shown in the catalogue, cart, wishlist and confirmation screens. */
    public record BookSummary(Long id, String title, Long authorId, String authorName, String description,
                              Book.Format format, String language, BigDecimal price, String coverUrl,
                              double rating, List<String> categories, LocalDate estimatedDelivery) {
        public static BookSummary from(Book b) {
            return new BookSummary(b.getId(), b.getTitle(), b.getAuthor().getId(), b.getAuthor().getName(),
                    b.getDescription(), b.getFormat(), b.getLanguage(), b.getPrice(), b.getCoverUrl(),
                    b.getRating(),
                    b.getCategories().stream().map(Category::getName).sorted().toList(),
                    LocalDate.now().plusDays(b.getDeliveryDays()));
        }
    }

    /** Product detail page. */
    public record BookDetail(BookSummary book, String publisher, int copiesSold, boolean inStock,
                             AuthorResponse author) {
        public static BookDetail from(Book b) {
            return new BookDetail(BookSummary.from(b), b.getPublisher(), b.getCopiesSold(), b.getStock() > 0,
                    AuthorResponse.from(b.getAuthor()));
        }
    }

    public record ReviewRequest(
            @Min(value = 1, message = "rating must be between 1 and 5")
            @Max(value = 5, message = "rating must be between 1 and 5") int rating,
            @NotBlank(message = "review text is required")
            @Size(max = 100, message = "review text must be at most 100 characters") String text) {
    }

    public record ReviewResponse(Long id, String userName, int rating, String text, Instant createdAt) {
        public static ReviewResponse from(Review r) {
            return new ReviewResponse(r.getId(), r.getUser().getName(), r.getRating(), r.getText(), r.getCreatedAt());
        }
    }

    public record PageResponse<T>(List<T> content, int page, int size, long totalElements, int totalPages) {
        public static <T> PageResponse<T> from(Page<T> page) {
            return new PageResponse<>(page.getContent(), page.getNumber(), page.getSize(),
                    page.getTotalElements(), page.getTotalPages());
        }
    }
}
