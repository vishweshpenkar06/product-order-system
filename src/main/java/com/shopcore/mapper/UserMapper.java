package com.shopcore.mapper;

import com.shopcore.dto.response.AuthResponse;
import com.shopcore.dto.response.UserResponse;
import com.shopcore.entity.User;
import org.springframework.stereotype.Component;

@Component
public class UserMapper {

    public UserResponse toResponse(User user) {
        return new UserResponse(user.getId(), user.getName(), user.getEmail(), user.getPhone(),
                user.getRole().getName(), user.getEnabled(), user.getCreatedAt());
    }

    public AuthResponse.UserSummary toSummary(User user) {
        return new AuthResponse.UserSummary(user.getId(), user.getName(), user.getEmail(),
                user.getRole().getName());
    }

    public AuthResponse.UserSummary toSummary(com.shopcore.security.CustomUserDetails principal) {
        return new AuthResponse.UserSummary(principal.getId(), principal.getName(),
                principal.getEmail(), principal.getRole());
    }
}
