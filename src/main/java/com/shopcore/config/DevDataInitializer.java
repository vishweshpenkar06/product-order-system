package com.shopcore.config;

import com.shopcore.entity.Category;
import com.shopcore.entity.Inventory;
import com.shopcore.entity.Product;
import com.shopcore.entity.Role;
import com.shopcore.entity.User;
import com.shopcore.enums.RoleName;
import com.shopcore.repository.CategoryRepository;
import com.shopcore.repository.InventoryRepository;
import com.shopcore.repository.ProductRepository;
import com.shopcore.repository.RoleRepository;
import com.shopcore.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Dev-profile demo seed (API Design Brief §7): demo admin/user, 4 categories and
 * 12 products — including one disabled, one with stock 1 and one with stock 0
 * for the insufficient-inventory demos. Idempotent (checked by email/name/SKU).
 */
@Slf4j
@Component
@Profile("dev")
@RequiredArgsConstructor
public class DevDataInitializer implements ApplicationRunner {

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final CategoryRepository categoryRepository;
    private final ProductRepository productRepository;
    private final InventoryRepository inventoryRepository;
    private final PasswordEncoder passwordEncoder;

    private record SeedProduct(String name, String sku, String price, String category, int stock, boolean enabled) {
    }

    private static final List<SeedProduct> PRODUCTS = List.of(
            new SeedProduct("Wireless Mouse", "MOU-001", "599.00", "Electronics", 25, true),
            new SeedProduct("Mechanical Keyboard", "KEY-002", "2999.00", "Electronics", 10, true),
            new SeedProduct("USB-C Hub", "HUB-003", "1499.00", "Electronics", 1, true),
            new SeedProduct("Laptop Stand", "STA-004", "999.00", "Electronics", 0, true),
            new SeedProduct("Legacy Phone", "PHO-005", "4999.00", "Electronics", 7, false),
            new SeedProduct("Java Concurrency in Practice", "BOK-001", "899.00", "Books", 15, true),
            new SeedProduct("Clean Architecture", "BOK-002", "749.00", "Books", 12, true),
            new SeedProduct("The Pragmatic Programmer", "BOK-003", "999.00", "Books", 8, true),
            new SeedProduct("Ceramic Dinner Set", "DIN-001", "2499.00", "Home & Kitchen", 6, true),
            new SeedProduct("Cast Iron Skillet", "SKI-002", "1299.00", "Home & Kitchen", 20, true),
            new SeedProduct("Cotton Hoodie", "HOD-001", "1199.00", "Fashion", 30, true),
            new SeedProduct("Running Shoes", "RUN-002", "3499.00", "Fashion", 4, true));

    private static final List<String> CATEGORIES = List.of(
            "Electronics", "Books", "Home & Kitchen", "Fashion");

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        ensureUser("admin@shopcore.com", "Admin@1234", "Demo Admin", RoleName.ADMIN);
        ensureUser("user@shopcore.com", "User@1234", "Demo User", RoleName.USER);

        Map<String, Category> byName = CATEGORIES.stream()
                .map(name -> categoryRepository.findAll().stream()
                        .filter(c -> c.getName().equalsIgnoreCase(name)).findFirst()
                        .orElseGet(() -> categoryRepository.save(Category.builder().name(name).build())))
                .collect(Collectors.toMap(Category::getName, c -> c));

        int created = 0;
        for (SeedProduct seed : PRODUCTS) {
            if (productRepository.existsBySkuIgnoreCase(seed.sku())) {
                continue;
            }
            Product product = productRepository.save(Product.builder()
                    .name(seed.name()).sku(seed.sku()).price(new BigDecimal(seed.price()))
                    .category(byName.get(seed.category())).enabled(seed.enabled()).build());
            inventoryRepository.save(Inventory.builder()
                    .product(product).quantity(seed.stock()).version(0L).build());
            created++;
        }
        if (created > 0) {
            log.info("Seeded {} dev products", created);
        }
    }

    private void ensureUser(String email, String rawPassword, String name, RoleName roleName) {
        if (userRepository.existsByEmailIgnoreCase(email)) {
            return;
        }
        Role role = roleRepository.findByName(roleName).orElseThrow();
        userRepository.save(User.builder()
                .name(name).email(email)
                .password(passwordEncoder.encode(rawPassword))
                .role(role).enabled(true).build());
        log.info("Seeded dev user {} ({})", email, roleName);
    }
}
