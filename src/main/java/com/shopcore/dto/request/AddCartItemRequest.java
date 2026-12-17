package com.shopcore.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record AddCartItemRequest(
        @NotNull @Schema(example = "1") Long productId,
        @NotNull @Min(1) @Max(100) @Schema(example = "2") Integer quantity) {
}
