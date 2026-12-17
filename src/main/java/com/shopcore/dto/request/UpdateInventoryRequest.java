package com.shopcore.dto.request;

import com.shopcore.enums.InventoryMode;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

public record UpdateInventoryRequest(
        @NotNull @Schema(example = "SET") InventoryMode mode,
        @NotNull @Schema(example = "40") Integer quantity) {
}
