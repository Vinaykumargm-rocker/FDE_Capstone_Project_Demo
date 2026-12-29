package com.bookworm.config;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import org.springframework.context.annotation.Configuration;

/** API metadata and the JWT "Authorize" button in Swagger UI. */
@Configuration
@OpenAPIDefinition(
        info = @Info(title = "Book Worm API", version = "1.0.0",
                description = "E-bookstore backend: catalogue, cart, orders, payments, wishlist and reviews."),
        security = @SecurityRequirement(name = "bearerAuth"))
@SecurityScheme(name = "bearerAuth", type = SecuritySchemeType.HTTP, scheme = "bearer", bearerFormat = "JWT")
public class OpenApiConfig {
}
