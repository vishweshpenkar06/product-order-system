package com.shopcore.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;

public record CreateProductRequest(
        @NotBlank @Size(max = 150) @Schema(example = "Wireless Mouse") String name,
        @Size(max = 2000) @Schema(example = "2.4GHz ergonomic mouse") String description,
        @NotBlank @Size(max = 50) @Schema(example = "MOU-001") String sku,
        @NotNull @DecimalMin("0.01") @Digits(integer = 10, fraction = 2)
        @Schema(example = "599.00") BigDecimal price,
        @NotNull @Schema(example = "1") Long categoryId,
        @NotNull @PositiveOrZero @Schema(example = "25") Integer initialStock,
        @Schema(example = "true") Boolean enabled) {
}
