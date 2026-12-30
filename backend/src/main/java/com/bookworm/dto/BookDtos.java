package com.bookworm.dto;

import com.bookworm.entity.Author;
import com.bookworm.entity.Book;
import com.bookworm.entity.Category;
import com.bookworm.entity.Review;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.data.domain.Page;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;

public final class BookDtos {

    private BookDtos() {
    }

    public record CategoryResponse(Long id, String name, boolean membersOnly) {
        public static CategoryResponse from(Category c) {
            return new CategoryResponse(c.getId(), c.getName(), c.isMembersOnly());
        }
    }

    public record CategoryRequest(
            @NotBlank(message = "name is required")
            @Size(max = 100, message = "name must be at most 100 characters") String name,
            boolean membersOnly) {
    }

    public record AuthorRequest(
            @NotBlank(message = "name is required")
            @Size(max = 100, message = "name must be at most 100 characters") String name,
            @Size(max = 1000, message = "bio must be at most 1000 characters") String bio,
            @Size(max = 255, message = "photoUrl must be at most 255 characters") String photoUrl) {
    }

    public record BookRequest(
            @NotBlank(message = "title is required")
            @Size(max = 255, message = "title must be at most 255 characters") String title,
            @Size(max = 1000, message = "description must be at most 1000 characters") String description,
            @NotNull(message = "format is required") Book.Format format,
            @NotBlank(message = "language is required")
            @Size(max = 50, message = "language must be at most 50 characters") String language,
            @NotNull(message = "price is required")
            @DecimalMin(value = "0.01", message = "price must be at least 0.01")
            @DecimalMax(value = "100000", message = "price must be at most 100000") BigDecimal price,
            @Size(max = 100, message = "publisher must be at most 100 characters") String publisher,
            @Size(max = 255, message = "coverUrl must be at most 255 characters") String coverUrl,
            @Min(value = 0, message = "stock cannot be negative") Integer stock,
            @Min(value = 1, message = "deliveryDays must be 1 to 60")
            @Max(value = 60, message = "deliveryDays must be 1 to 60") Integer deliveryDays,
            @NotNull(message = "authorId is required") Long authorId,
            @NotEmpty(message = "at least one category is required") List<Long> categoryIds) {
    }

    public record AuthorResponse(Long id, String name, String bio, String photoUrl) {
        public static AuthorResponse from(Author a) {
            return new AuthorResponse(a.getId(), a.getName(), a.getBio(), a.getPhotoUrl());
        }
    }

    /** Everything an admin needs to edit a book; the public payloads hide stock, delivery days and category ids. */
    public record AdminBookResponse(Long id, String title, String description, Book.Format format, String language,
                                    BigDecimal price, String publisher, String coverUrl, int stock, int deliveryDays,
                                    int copiesSold, double rating, Long authorId, String authorName,
                                    List<Long> categoryIds, List<String> categories) {
        public static AdminBookResponse from(Book b) {
            List<Category> sorted = b.getCategories().stream().sorted(Comparator.comparing(Category::getName)).toList();
            return new AdminBookResponse(b.getId(), b.getTitle(), b.getDescription(), b.getFormat(), b.getLanguage(),
                    b.getPrice(), b.getPublisher(), b.getCoverUrl(), b.getStock(), b.getDeliveryDays(),
                    b.getCopiesSold(), b.getRating(), b.getAuthor().getId(), b.getAuthor().getName(),
                    sorted.stream().map(Category::getId).toList(), sorted.stream().map(Category::getName).toList());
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
