package com.shopcore.service;

import com.shopcore.dto.request.LoginRequest;
import com.shopcore.dto.request.RegisterRequest;
import com.shopcore.dto.response.AuthResponse;
import com.shopcore.dto.response.UserResponse;
import com.shopcore.entity.Role;
import com.shopcore.entity.User;
import com.shopcore.enums.RoleName;
import com.shopcore.exception.AccountDisabledException;
import com.shopcore.exception.DuplicateResourceException;
import com.shopcore.exception.InvalidCredentialsException;
import com.shopcore.exception.ResourceNotFoundException;
import com.shopcore.mapper.UserMapper;
import com.shopcore.repository.RoleRepository;
import com.shopcore.repository.UserRepository;
import com.shopcore.security.CustomUserDetails;
import com.shopcore.security.JwtService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AuthService {

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;
    private final UserMapper userMapper;

    /** Registers a new account; role is always USER (PRD F-01). */
    @Transactional
    public UserResponse register(RegisterRequest request) {
        if (userRepository.existsByEmailIgnoreCase(request.email())) {
            throw new DuplicateResourceException("Email already registered: " + request.email());
        }
        Role userRole = roleRepository.findByName(RoleName.USER)
                .orElseThrow(() -> new ResourceNotFoundException("Role", RoleName.USER));
        User user = User.builder()
                .name(request.name())
                .email(request.email())
                .password(passwordEncoder.encode(request.password()))
                .phone(request.phone())
                .role(userRole)
                .enabled(true)
                .build();
        User saved = userRepository.save(user);
        log.info("Registered user id={} email={}", saved.getId(), saved.getEmail());
        return userMapper.toResponse(saved);
    }

    /** Authenticates and returns a JWT access token (PRD F-02). */
    public AuthResponse login(LoginRequest request) {
        Authentication authentication;
        try {
            authentication = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(request.email(), request.password()));
        } catch (DisabledException e) {
            throw new AccountDisabledException();
        } catch (BadCredentialsException e) {
            throw new InvalidCredentialsException("Invalid email or password");
        }
        CustomUserDetails principal = (CustomUserDetails) authentication.getPrincipal();
        User user = userRepository.findById(principal.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User", principal.getId()));
        String token = jwtService.generateToken(user);
        return new AuthResponse(token, "Bearer", jwtService.getExpirationSeconds(), userMapper.toSummary(user));
    }

    /** Current authenticated user (PRD F-03). */
    public UserResponse me(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User", userId));
        return userMapper.toResponse(user);
    }
}
