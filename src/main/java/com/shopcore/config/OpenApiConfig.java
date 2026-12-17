package com.shopcore.config;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import org.springframework.context.annotation.Configuration;

/** Swagger UI at /swagger-ui.html with bearer JWT auth (Authorize button). */
@Configuration
@OpenAPIDefinition(
        info = @Info(title = "ShopCore API", version = "1.0.0",
                description = "Product Management & Order Processing. Roles: USER (shopper), "
                        + "ADMIN (catalog/inventory), SUPER_ADMIN (users, categories, all orders). "
                        + "Register/login, then click Authorize and paste the accessToken."),
        security = @SecurityRequirement(name = "bearerAuth"))
@SecurityScheme(name = "bearerAuth", type = SecuritySchemeType.HTTP, scheme = "bearer", bearerFormat = "JWT")
public class OpenApiConfig {
}
