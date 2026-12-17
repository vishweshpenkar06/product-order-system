package com.shopcore.dto.response;

import com.shopcore.enums.RoleName;

public record AuthResponse(
        String accessToken,
        String tokenType,
        long expiresInSeconds,
        UserSummary user) {

    /** Compact user view embedded in the login response. */
    public record UserSummary(Long id, String name, String email, RoleName role) {
    }
}
