package com.bookworm.dto;

import com.bookworm.entity.NewBookRequest;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;

public final class NewBookRequestDtos {

    private NewBookRequestDtos() {
    }

    @Schema(name = "NewBookRequestCreate")
    public record Create(
            @NotBlank(message = "title is required")
            @Size(max = 200, message = "title must be at most 200 characters") String title,
            @NotBlank(message = "author is required")
            @Size(max = 200, message = "author must be at most 200 characters") String author,
            @NotBlank(message = "isbn is required")
            @Size(max = 20, message = "isbn must be at most 20 characters") String isbn) {
    }

    @Schema(name = "NewBookRequestReview")
    public record Review(
            @NotNull(message = "status is required") NewBookRequest.Status status,
            @Size(max = 500, message = "adminNote must be at most 500 characters") String adminNote) {
    }

    @Schema(name = "NewBookRequestResponse")
    public record Response(Long id, String title, String author, String isbn, boolean verified,
                           String verificationNote, NewBookRequest.Status status, String adminNote,
                           String requesterName, String requesterEmail, Instant createdAt, Instant updatedAt) {
        public static Response from(NewBookRequest r) {
            return new Response(r.getId(), r.getTitle(), r.getAuthor(), r.getIsbn(), r.isVerified(),
                    r.getVerificationNote(), r.getStatus(), r.getAdminNote(), r.getUser().getName(),
                    r.getUser().getEmail(), r.getCreatedAt(), r.getUpdatedAt());
        }
    }
}
