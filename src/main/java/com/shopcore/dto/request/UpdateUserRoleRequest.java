package com.shopcore.dto.request;

import com.shopcore.enums.RoleName;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

public record UpdateUserRoleRequest(
        @NotNull @Schema(example = "ADMIN") RoleName role) {
}
