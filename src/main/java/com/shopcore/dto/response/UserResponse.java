package com.shopcore.dto.response;

import com.shopcore.enums.RoleName;

import java.time.Instant;

public record UserResponse(
        Long id,
        String name,
        String email,
        String phone,
        RoleName role,
        Boolean enabled,
        Instant createdAt) {
}
