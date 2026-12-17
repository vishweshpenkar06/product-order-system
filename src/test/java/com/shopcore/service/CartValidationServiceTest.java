package com.shopcore.service;

import com.shopcore.dto.response.CartValidationResponse;
import com.shopcore.entity.Cart;
import com.shopcore.entity.CartItem;
import com.shopcore.entity.Inventory;
import com.shopcore.entity.Product;
import com.shopcore.enums.CartIssueType;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class CartValidationServiceTest {

    private final CartValidationService service = new CartValidationService();

    private Product product(long id, String price, boolean enabled, int stock) {
        Product p = Product.builder().id(id).name("P" + id).sku("S" + id)
                .price(new BigDecimal(price)).enabled(enabled).build();
        p.setInventory(Inventory.builder().product(p).quantity(stock).build());
        return p;
    }

    private Cart cartWith(String priceAtAdd, int qty, Product p) {
        CartItem item = CartItem.builder().product(p).quantity(qty)
                .priceAtAdd(new BigDecimal(priceAtAdd)).build();
        return Cart.builder().items(new java.util.ArrayList<>(List.of(item))).build();
    }

    @Test
    void validate_emptyCart_reportsCartEmpty() {
        CartValidationResponse r = service.validate(Cart.builder().items(new java.util.ArrayList<>()).build());
        assertThat(r.valid()).isFalse();
        assertThat(r.issues()).extracting("type").containsExactly(CartIssueType.CART_EMPTY);
    }

    @Test
    void validate_nullCart_reportsCartEmpty() {
        assertThat(service.validate(null).valid()).isFalse();
    }

    @Test
    void validate_disabledProduct_reportsBlockingIssue() {
        CartValidationResponse r = service.validate(cartWith("100.00", 1, product(1, "100.00", false, 5)));
        assertThat(r.valid()).isFalse();
        assertThat(r.issues()).anyMatch(i -> i.type() == CartIssueType.PRODUCT_DISABLED && i.blocking());
    }

    @Test
    void validate_insufficientStock_reportsRequestedAndAvailable() {
        CartValidationResponse r = service.validate(cartWith("100.00", 6, product(1, "100.00", true, 5)));
        assertThat(r.valid()).isFalse();
        assertThat(r.issues()).anyMatch(i -> i.type() == CartIssueType.INSUFFICIENT_STOCK
                && i.requested() == 6 && i.available() == 5);
    }

    @Test
    void validate_priceChanged_isNonBlockingWarning() {
        CartValidationResponse r = service.validate(cartWith("90.00", 1, product(1, "100.00", true, 5)));
        assertThat(r.valid()).isTrue();
        assertThat(r.issues()).hasSize(1);
        assertThat(r.issues().get(0).type()).isEqualTo(CartIssueType.PRICE_CHANGED);
        assertThat(r.issues().get(0).blocking()).isFalse();
    }

    @Test
    void validate_healthyCart_isValidWithSubtotal() {
        CartValidationResponse r = service.validate(cartWith("100.00", 2, product(1, "100.00", true, 5)));
        assertThat(r.valid()).isTrue();
        assertThat(r.issues()).isEmpty();
        assertThat(r.subtotal()).isEqualByComparingTo("200.00");
    }
}
