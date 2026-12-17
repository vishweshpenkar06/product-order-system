package com.shopcore;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.*;
import org.springframework.test.context.ActiveProfiles;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * End-to-end flows against a real PostgreSQL (Testcontainers):
 * happy path, RBAC matrix, insufficient stock, payment rollback, disabled product.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Testcontainers
@ActiveProfiles("test")
class FullFlowIntegrationTest {

    @Container
    @ServiceConnection
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired
    TestRestTemplate rest;

    private static final ParameterizedTypeReference<JsonNode> JSON = new ParameterizedTypeReference<>() {
    };

    private String suffix() {
        return UUID.randomUUID().toString().substring(0, 8);
    }

    private ResponseEntity<JsonNode> call(HttpMethod method, String path, Object body, String token) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        if (token != null) {
            headers.setBearerAuth(token);
        }
        return rest.exchange(path, method, new HttpEntity<>(body, headers), JSON);
    }

    private String superAdminToken() {
        var login = call(HttpMethod.POST, "/api/v1/auth/login",
                Map.of("email", "superadmin@shopcore.com", "password", "SuperAdmin@123"), null);
        assertThat(login.getStatusCode()).isEqualTo(HttpStatus.OK);
        return login.getBody().get("accessToken").asText();
    }

    private String registerAndLogin(String email) {
        var reg = call(HttpMethod.POST, "/api/v1/auth/register",
                Map.of("name", "Flow User", "email", email, "password", "Passw0rd123"), null);
        assertThat(reg.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        var login = call(HttpMethod.POST, "/api/v1/auth/login",
                Map.of("email", email, "password", "Passw0rd123"), null);
        assertThat(login.getStatusCode()).isEqualTo(HttpStatus.OK);
        return login.getBody().get("accessToken").asText();
    }

    private JsonNode createProduct(String saToken, int stock) {
        String s = suffix();
        var category = call(HttpMethod.POST, "/api/v1/super-admin/categories",
                Map.of("name", "Cat-" + s, "description", "flow"), saToken);
        assertThat(category.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        long categoryId = category.getBody().get("id").asLong();
        var product = call(HttpMethod.POST, "/api/v1/admin/products",
                Map.of("name", "Flow Mouse", "description", "x", "sku", "SKU-" + s,
                        "price", 100.00, "categoryId", categoryId, "initialStock", stock, "enabled", true),
                saToken);
        assertThat(product.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        return product.getBody();
    }

    private long addAddress(String token) {
        var addr = call(HttpMethod.POST, "/api/v1/addresses",
                Map.of("fullName", "Flow User", "line1", "1 Rd", "city", "Pune", "state", "MH",
                        "postalCode", "411001", "country", "India", "phone", "9876543210",
                        "isDefault", true), token);
        assertThat(addr.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        return addr.getBody().get("id").asLong();
    }

    private int stockOf(long productId) {
        var p = call(HttpMethod.GET, "/api/v1/products/" + productId, null, null);
        assertThat(p.getStatusCode()).isEqualTo(HttpStatus.OK);
        return p.getBody().get("availableQuantity").asInt();
    }

    @Test
    void fullHappyPath_registerBrowseCartAddressCheckout_reducesStock() {
        String sa = superAdminToken();
        JsonNode product = createProduct(sa, 5);
        long productId = product.get("id").asLong();
        String userToken = registerAndLogin("happy-" + suffix() + "@example.com");
        long addressId = addAddress(userToken);

        var listed = call(HttpMethod.GET, "/api/v1/products?categoryId=" + product.get("categoryId").asLong()
                + "&page=0&size=10&sort=price,asc", null, null);
        assertThat(listed.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(listed.getBody().get("content").size()).isGreaterThan(0);

        var cart = call(HttpMethod.POST, "/api/v1/cart/items",
                Map.of("productId", productId, "quantity", 2), userToken);
        assertThat(cart.getStatusCode()).isEqualTo(HttpStatus.OK);

        var validate = call(HttpMethod.POST, "/api/v1/cart/validate", null, userToken);
        assertThat(validate.getBody().get("valid").asBoolean()).isTrue();

        var checkout = call(HttpMethod.POST, "/api/v1/orders/checkout",
                Map.of("addressId", addressId, "paymentMethod", "MOCK_CARD"), userToken);
        assertThat(checkout.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(checkout.getBody().get("status").asText()).isEqualTo("PLACED");
        assertThat(checkout.getBody().get("totalAmount").asDouble()).isEqualTo(200.0);

        assertThat(stockOf(productId)).isEqualTo(3);

        var orders = call(HttpMethod.GET, "/api/v1/orders", null, userToken);
        assertThat(orders.getBody().get("totalElements").asLong()).isEqualTo(1);

        var allOrders = call(HttpMethod.GET, "/api/v1/super-admin/orders?page=0&size=10", null, sa);
        assertThat(allOrders.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(allOrders.getBody().get("totalElements").asLong()).isGreaterThan(0);

        var cartAfter = call(HttpMethod.GET, "/api/v1/cart", null, userToken);
        assertThat(cartAfter.getBody().get("totalItems").asInt()).isEqualTo(0);
    }

    @Test
    void rbacMatrix_userForbiddenFromAdmin_adminForbiddenFromSuperAdmin_anonymous401() {
        String sa = superAdminToken();
        String userEmail = "rbac-" + suffix() + "@example.com";
        String userToken = registerAndLogin(userEmail);

        var userPostProduct = call(HttpMethod.POST, "/api/v1/admin/products", Map.of(), userToken);
        assertThat(userPostProduct.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);

        // Promote the user to ADMIN via super admin; new login carries the new role.
        long userId = call(HttpMethod.GET, "/api/v1/auth/me", null, userToken)
                .getBody().get("id").asLong();
        var promote = call(HttpMethod.PATCH, "/api/v1/super-admin/users/" + userId + "/role",
                Map.of("role", "ADMIN"), sa);
        assertThat(promote.getStatusCode()).isEqualTo(HttpStatus.OK);
        String adminToken = call(HttpMethod.POST, "/api/v1/auth/login",
                Map.of("email", userEmail, "password", "Passw0rd123"), null)
                .getBody().get("accessToken").asText();

        var adminRoleChange = call(HttpMethod.PATCH, "/api/v1/super-admin/users/" + userId + "/role",
                Map.of("role", "USER"), adminToken);
        assertThat(adminRoleChange.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);

        var anonymous = call(HttpMethod.GET, "/api/v1/cart", null, null);
        assertThat(anonymous.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void insufficientInventory_checkout409AndStockUnchanged() {
        String sa = superAdminToken();
        JsonNode product = createProduct(sa, 1);
        long productId = product.get("id").asLong();
        String userToken = registerAndLogin("short-" + suffix() + "@example.com");
        long addressId = addAddress(userToken);
        call(HttpMethod.POST, "/api/v1/cart/items",
                Map.of("productId", productId, "quantity", 3), userToken);

        var checkout = call(HttpMethod.POST, "/api/v1/orders/checkout",
                Map.of("addressId", addressId, "paymentMethod", "COD"), userToken);

        assertThat(checkout.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(checkout.getBody().get("code").asText()).isEqualTo("INSUFFICIENT_INVENTORY");
        assertThat(checkout.getBody().get("details").get(0).get("available").asInt()).isEqualTo(1);
        assertThat(stockOf(productId)).isEqualTo(1);
        var orders = call(HttpMethod.GET, "/api/v1/orders", null, userToken);
        assertThat(orders.getBody().get("totalElements").asLong()).isEqualTo(0);
    }

    @Test
    void paymentFailure_checkout402RollsBackStockAndCart() {
        String sa = superAdminToken();
        JsonNode product = createProduct(sa, 3);
        long productId = product.get("id").asLong();
        String userToken = registerAndLogin("payfail-" + suffix() + "@example.com");
        long addressId = addAddress(userToken);
        call(HttpMethod.POST, "/api/v1/cart/items",
                Map.of("productId", productId, "quantity", 2), userToken);

        var checkout = call(HttpMethod.POST, "/api/v1/orders/checkout",
                Map.of("addressId", addressId, "paymentMethod", "MOCK_CARD",
                        "simulatePaymentFailure", true), userToken);

        assertThat(checkout.getStatusCode()).isEqualTo(HttpStatus.PAYMENT_REQUIRED);
        assertThat(checkout.getBody().get("code").asText()).isEqualTo("PAYMENT_FAILED");
        assertThat(stockOf(productId)).isEqualTo(3);
        var cart = call(HttpMethod.GET, "/api/v1/cart", null, userToken);
        assertThat(cart.getBody().get("totalItems").asInt()).isEqualTo(2);
    }

    @Test
    void disabledProduct_validateReportsIssueAndCheckout422() {
        String sa = superAdminToken();
        JsonNode product = createProduct(sa, 5);
        long productId = product.get("id").asLong();
        String userToken = registerAndLogin("disabled-" + suffix() + "@example.com");
        long addressId = addAddress(userToken);
        call(HttpMethod.POST, "/api/v1/cart/items",
                Map.of("productId", productId, "quantity", 1), userToken);

        var disable = call(HttpMethod.PATCH, "/api/v1/admin/products/" + productId + "/status",
                Map.of("enabled", false), sa);
        assertThat(disable.getStatusCode()).isEqualTo(HttpStatus.OK);

        var validate = call(HttpMethod.POST, "/api/v1/cart/validate", null, userToken);
        assertThat(validate.getBody().get("valid").asBoolean()).isFalse();
        assertThat(validate.getBody().get("issues").get(0).get("type").asText())
                .isEqualTo("PRODUCT_DISABLED");

        // Checkout re-validates internally even though client skipped /cart/validate.
        var checkout = call(HttpMethod.POST, "/api/v1/orders/checkout",
                Map.of("addressId", addressId, "paymentMethod", "COD"), userToken);
        assertThat(checkout.getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
        assertThat(checkout.getBody().get("code").asText()).isEqualTo("INVALID_CART");
    }
}
