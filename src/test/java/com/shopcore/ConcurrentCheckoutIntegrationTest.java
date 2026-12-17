package com.shopcore;

import com.shopcore.dto.request.CheckoutRequest;
import com.shopcore.entity.*;
import com.shopcore.enums.CartStatus;
import com.shopcore.enums.PaymentMethod;
import com.shopcore.enums.RoleName;
import com.shopcore.repository.*;
import com.shopcore.service.CheckoutService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.test.context.ActiveProfiles;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * AC-5: five shoppers race for the last 3 units — exactly 3 checkouts succeed,
 * the rest get 409, and stock ends at exactly 0 (never negative).
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@Testcontainers
@ActiveProfiles("test")
class ConcurrentCheckoutIntegrationTest {

    @Container
    @ServiceConnection
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired CheckoutService checkoutService;
    @Autowired UserRepository userRepository;
    @Autowired RoleRepository roleRepository;
    @Autowired CategoryRepository categoryRepository;
    @Autowired ProductRepository productRepository;
    @Autowired InventoryRepository inventoryRepository;
    @Autowired AddressRepository addressRepository;
    @Autowired CartRepository cartRepository;

    @Test
    void concurrentCheckout_lastUnits_exactlyThreeSucceedAndStockEndsAtZero() throws Exception {
        Role userRole = roleRepository.findByName(RoleName.USER).orElseThrow();
        Category category = categoryRepository.save(Category.builder()
                .name("Race-" + UUID.randomUUID()).build());
        Product product = productRepository.save(Product.builder()
                .name("Race Mouse").sku("RACE-" + UUID.randomUUID())
                .price(new BigDecimal("10.00")).category(category).enabled(true).build());
        inventoryRepository.save(Inventory.builder().product(product).quantity(3).version(0L).build());

        record Buyer(long userId, long addressId) {
        }
        List<Buyer> buyers = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            User user = userRepository.save(User.builder()
                    .name("Racer" + i).email("race-" + UUID.randomUUID() + "@example.com")
                    .password("x").role(userRole).enabled(true).build());
            Address address = addressRepository.save(Address.builder()
                    .user(user).fullName("Racer" + i).line1("1 Rd").city("Pune").state("MH")
                    .postalCode("411001").country("India").phone("9876543210").isDefault(true).build());
            Cart cart = Cart.builder().user(user).status(CartStatus.ACTIVE).build();
            cart.getItems().add(CartItem.builder().cart(cart).product(product).quantity(1)
                    .priceAtAdd(new BigDecimal("10.00")).build());
            cartRepository.save(cart);
            buyers.add(new Buyer(user.getId(), address.getId()));
        }

        AtomicInteger successes = new AtomicInteger();
        AtomicInteger conflicts = new AtomicInteger();
        ExecutorService executor = Executors.newFixedThreadPool(5);
        List<Future<?>> futures = new ArrayList<>();
        for (Buyer buyer : buyers) {
            futures.add(executor.submit(() -> {
                try {
                    checkoutService.checkout(buyer.userId(),
                            new CheckoutRequest(buyer.addressId(), PaymentMethod.MOCK_CARD, false));
                    successes.incrementAndGet();
                } catch (RuntimeException e) {
                    if ("INSUFFICIENT_INVENTORY".equals(
                            e instanceof com.shopcore.exception.BaseApiException base
                                    ? base.getCode().name() : "")) {
                        conflicts.incrementAndGet();
                    } else {
                        throw e;
                    }
                }
            }));
        }
        for (Future<?> f : futures) {
            f.get();
        }
        executor.shutdown();

        assertThat(successes.get()).isEqualTo(3);
        assertThat(conflicts.get()).isEqualTo(2);
        int remaining = inventoryRepository.findByProductId(product.getId()).orElseThrow().getQuantity();
        assertThat(remaining).isEqualTo(0);
    }
}
