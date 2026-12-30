package com.bookworm.dto;

import com.bookworm.entity.User;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public final class AuthDtos {

    private AuthDtos() {
    }

    public record RegisterRequest(
            @NotBlank(message = "name is required")
            @Size(max = 100, message = "name must be at most 100 characters") String name,
            @NotBlank(message = "email is required")
            @Email(message = "email is invalid")
            @Size(max = 254, message = "email must be at most 254 characters") String email,
            // 72 bytes is the most BCrypt hashes, so longer passwords would be silently truncated.
            @NotBlank(message = "password is required")
            @Size(min = 8, max = 72, message = "password must be 8 to 72 characters")
            @Pattern(regexp = "^(?=.*[A-Za-z])(?=.*\\d).*$", message = "password must contain a letter and a digit")
            String password) {
    }

    public record LoginRequest(
            @NotBlank(message = "email is required")
            @Size(max = 254, message = "email must be at most 254 characters") String email,
            @NotBlank(message = "password is required")
            @Size(max = 72, message = "password must be at most 72 characters") String password) {
    }

    public record UserResponse(Long id, String name, String email, int giftPoints, User.Role role) {
        public static UserResponse from(User user) {
            return new UserResponse(user.getId(), user.getName(), user.getEmail(), user.getGiftPoints(),
                    user.getRole());
        }
    }

    public record AuthResponse(String token, UserResponse user) {
    }
}
