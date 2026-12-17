package com.shopcore.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.*;

public record RegisterRequest(
        @NotBlank @Size(min = 2, max = 100)
        @Schema(example = "Asha Rao") String name,

        @NotBlank @Email
        @Schema(example = "asha@example.com") String email,

        @NotBlank @Size(min = 8, max = 64)
        @Pattern(regexp = "^(?=.*[A-Za-z])(?=.*\\d).*$",
                message = "password must contain at least one letter and one digit")
        @Schema(example = "Passw0rd123") String password,

        @Pattern(regexp = "^[0-9+\\-\\s]{7,20}$", message = "invalid phone number")
        @Schema(example = "9876543210") String phone) {
}
