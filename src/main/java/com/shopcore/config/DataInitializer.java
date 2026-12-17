package com.shopcore.config;

import com.shopcore.entity.Role;
import com.shopcore.entity.User;
import com.shopcore.enums.RoleName;
import com.shopcore.repository.RoleRepository;
import com.shopcore.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Seeds roles (if Flyway rows are somehow absent) and the SUPER_ADMIN account
 * from app.seed.* config. Dev demo data is added by DevDataInitializer (dev profile).
 * Idempotent: safe to run on every startup.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class DataInitializer implements ApplicationRunner {

    private final RoleRepository roleRepository;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    @Value("${app.seed.super-admin-email}")
    private String superAdminEmail;

    @Value("${app.seed.super-admin-password}")
    private String superAdminPassword;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        ensureRole(RoleName.USER, "Shopper");
        ensureRole(RoleName.ADMIN, "Catalog and inventory manager");
        ensureRole(RoleName.SUPER_ADMIN, "System owner");
        ensureSuperAdmin();
    }

    private void ensureRole(RoleName name, String description) {
        if (roleRepository.findByName(name).isEmpty()) {
            roleRepository.save(Role.builder().name(name).description(description).build());
            log.info("Seeded role {}", name);
        }
    }

    private void ensureSuperAdmin() {
        if (userRepository.existsByEmailIgnoreCase(superAdminEmail)) {
            return;
        }
        Role superAdminRole = roleRepository.findByName(RoleName.SUPER_ADMIN).orElseThrow();
        User user = User.builder()
                .name("Super Admin")
                .email(superAdminEmail)
                .password(passwordEncoder.encode(superAdminPassword))
                .role(superAdminRole)
                .enabled(true)
                .build();
        userRepository.save(user);
        log.info("Seeded SUPER_ADMIN {}", superAdminEmail);
    }
}
