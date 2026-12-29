package com.bookworm.dto;

import com.bookworm.entity.User;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public final class AuthDtos {

    private AuthDtos() {
    }

    public record RegisterRequest(
            @NotBlank(message = "name is required") String name,
            @NotBlank(message = "email is required") @Email(message = "email is invalid") String email,
            @NotBlank(message = "password is required")
            @Size(min = 8, message = "password must be at least 8 characters") String password) {
    }

    public record LoginRequest(
            @NotBlank(message = "email is required") String email,
            @NotBlank(message = "password is required") String password) {
    }

    public record UserResponse(Long id, String name, String email, int giftPoints) {
        public static UserResponse from(User user) {
            return new UserResponse(user.getId(), user.getName(), user.getEmail(), user.getGiftPoints());
        }
    }

    public record AuthResponse(String token, UserResponse user) {
    }
}
