package com.shopcore.util;

import com.shopcore.exception.AccessDeniedBusinessException;
import com.shopcore.security.CustomUserDetails;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

/** Access to the authenticated principal (never trust ids from request bodies). */
public final class SecurityUtils {

    private SecurityUtils() {
    }

    public static CustomUserDetails currentUser() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !(auth.getPrincipal() instanceof CustomUserDetails principal)) {
            throw new AccessDeniedBusinessException("Authentication required");
        }
        return principal;
    }

    public static Long currentUserId() {
        return currentUser().getId();
    }
}
