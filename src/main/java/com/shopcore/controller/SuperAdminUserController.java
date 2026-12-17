package com.shopcore.controller;

import com.shopcore.dto.request.UpdateUserRoleRequest;
import com.shopcore.dto.request.UpdateUserStatusRequest;
import com.shopcore.dto.response.PageResponse;
import com.shopcore.dto.response.UserResponse;
import com.shopcore.enums.RoleName;
import com.shopcore.service.UserService;
import com.shopcore.util.SecurityUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

@Tag(name = "Super Admin - Users", description = "User & role management (SUPER_ADMIN only)")
@RestController
@RequestMapping("/api/v1/super-admin/users")
@RequiredArgsConstructor
@PreAuthorize("hasRole('SUPER_ADMIN')")
@Validated
public class SuperAdminUserController {

    private final UserService userService;

    @Operation(summary = "List users, filter by role/enabled/q")
    @GetMapping
    public PageResponse<UserResponse> list(
            @RequestParam(required = false) RoleName role,
            @RequestParam(required = false) Boolean enabled,
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "10") @Min(1) @Max(100) int size) {
        var pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.ASC, "id"));
        return userService.search(role, enabled, q, pageable);
    }

    @Operation(summary = "User detail")
    @GetMapping("/{id}")
    public UserResponse get(@PathVariable Long id) {
        return userService.getById(id);
    }

    @Operation(summary = "Change user role (cannot demote self/last SUPER_ADMIN)")
    @PatchMapping("/{id}/role")
    public UserResponse changeRole(@PathVariable Long id, @Valid @RequestBody UpdateUserRoleRequest request) {
        return userService.changeRole(SecurityUtils.currentUserId(), id, request);
    }

    @Operation(summary = "Enable/disable user (cannot disable self)")
    @PatchMapping("/{id}/status")
    public UserResponse changeStatus(@PathVariable Long id, @Valid @RequestBody UpdateUserStatusRequest request) {
        return userService.changeStatus(SecurityUtils.currentUserId(), id, request);
    }
}
