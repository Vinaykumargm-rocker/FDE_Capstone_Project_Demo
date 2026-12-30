package com.bookworm.config;

import com.bookworm.entity.User;
import com.bookworm.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Creates (or promotes) the first ADMIN when {@code app.admin.email} and {@code app.admin.password} are set
 * (env APP_ADMIN_EMAIL / APP_ADMIN_PASSWORD). There are no default credentials: without both, nothing happens.
 */
@Component
@RequiredArgsConstructor
public class AdminBootstrap implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminBootstrap.class);

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    @Value("${app.admin.email:}")
    private String email;

    @Value("${app.admin.password:}")
    private String password;

    @Override
    @Transactional
    public void run(String... args) {
        if (email.isBlank() || password.isBlank()) {
            return;
        }
        String normalised = email.trim().toLowerCase();
        User user = userRepository.findByEmail(normalised).orElseGet(() -> User.builder()
                .name("Administrator").email(normalised).passwordHash(passwordEncoder.encode(password)).build());
        user.setRole(User.Role.ADMIN);
        userRepository.save(user);
        log.info("Admin account ready: {}", normalised);
    }
}
