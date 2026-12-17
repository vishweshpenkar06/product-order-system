package com.shopcore.controller;

import com.shopcore.dto.request.LoginRequest;
import com.shopcore.dto.request.RegisterRequest;
import com.shopcore.dto.response.AuthResponse;
import com.shopcore.dto.response.UserResponse;
import com.shopcore.service.AuthService;
import com.shopcore.util.SecurityUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URI;

@Tag(name = "Auth", description = "Register, login and current-user endpoints")
@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    @Operation(summary = "Register a new USER account")
    @ApiResponses({@ApiResponse(responseCode = "201", description = "Registered"),
            @ApiResponse(responseCode = "400", description = "VALIDATION_FAILED"),
            @ApiResponse(responseCode = "409", description = "DUPLICATE_RESOURCE")})
    @PostMapping("/register")
    public ResponseEntity<UserResponse> register(@Valid @RequestBody RegisterRequest request) {
        UserResponse created = authService.register(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .location(URI.create("/api/v1/auth/me"))
                .body(created);
    }

    @Operation(summary = "Login with email + password, returns JWT")
    @ApiResponses({@ApiResponse(responseCode = "200", description = "OK"),
            @ApiResponse(responseCode = "401", description = "INVALID_CREDENTIALS / ACCOUNT_DISABLED")})
    @PostMapping("/login")
    public AuthResponse login(@Valid @RequestBody LoginRequest request) {
        return authService.login(request);
    }

    @Operation(summary = "Current authenticated user")
    @GetMapping("/me")
    public UserResponse me() {
        return authService.me(SecurityUtils.currentUserId());
    }
}
