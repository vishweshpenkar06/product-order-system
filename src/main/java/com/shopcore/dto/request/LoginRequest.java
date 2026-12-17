package com.shopcore.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

public record LoginRequest(
        @NotBlank @Email @Schema(example = "asha@example.com") String email,
        @NotBlank @Schema(example = "Passw0rd123") String password) {
}
