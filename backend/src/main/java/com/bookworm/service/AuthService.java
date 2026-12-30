package com.bookworm.service;

import com.bookworm.dto.AuthDtos.AuthResponse;
import com.bookworm.dto.AuthDtos.LoginRequest;
import com.bookworm.dto.AuthDtos.RegisterRequest;
import com.bookworm.dto.AuthDtos.UserResponse;
import com.bookworm.entity.User;
import com.bookworm.exception.ConflictException;
import com.bookworm.repository.UserRepository;
import com.bookworm.security.JwtService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public AuthResponse register(RegisterRequest request) {
        String email = request.email().trim().toLowerCase();
        if (userRepository.existsByEmail(email)) {
            throw new ConflictException("Email is already registered");
        }
        User user = userRepository.save(User.builder()
                .name(request.name().trim())
                .email(email)
                .passwordHash(passwordEncoder.encode(request.password()))
                .build());
        return new AuthResponse(jwtService.generateToken(user.getEmail()), UserResponse.from(user));
    }

    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest request) {
        User user = userRepository.findByEmail(request.email().trim().toLowerCase())
                .filter(u -> passwordEncoder.matches(request.password(), u.getPasswordHash()))
                .orElseThrow(() -> new BadCredentialsException("Invalid credentials"));
        return new AuthResponse(jwtService.generateToken(user.getEmail()), UserResponse.from(user));
    }

    @Transactional(readOnly = true)
    public UserResponse me(User principal) {
        return UserResponse.from(userRepository.findById(principal.getId()).orElseThrow());
    }
}
