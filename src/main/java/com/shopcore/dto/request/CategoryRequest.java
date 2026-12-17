package com.shopcore.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CategoryRequest(
        @NotBlank @Size(max = 100) @Schema(example = "Electronics") String name,
        @Size(max = 500) @Schema(example = "Gadgets and devices") String description) {
}
