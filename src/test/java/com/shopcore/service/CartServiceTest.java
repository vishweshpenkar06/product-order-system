package com.shopcore.service;

import com.shopcore.dto.request.AddCartItemRequest;
import com.shopcore.dto.response.CartResponse;
import com.shopcore.entity.Cart;
import com.shopcore.entity.CartItem;
import com.shopcore.entity.Inventory;
import com.shopcore.entity.Product;
import com.shopcore.entity.User;
import com.shopcore.enums.CartStatus;
import com.shopcore.exception.InvalidOperationException;
import com.shopcore.exception.ProductDisabledException;
import com.shopcore.exception.ResourceNotFoundException;
import com.shopcore.mapper.CartMapper;
import com.shopcore.repository.CartRepository;
import com.shopcore.repository.ProductRepository;
import com.shopcore.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class CartServiceTest {

    @Mock CartRepository cartRepository;
    @Mock ProductRepository productRepository;
    @Mock UserRepository userRepository;

    CartService cartService;
    User user;
    Product product;

    @BeforeEach
    void setUp() {
        cartService = new CartService(cartRepository, productRepository, userRepository, new CartMapper());
        user = User.builder().id(1L).name("Asha").email("asha@example.com").enabled(true).build();
        product = Product.builder().id(10L).name("Mouse").sku("MOU-1").price(new BigDecimal("100.00"))
                .enabled(true).build();
        product.setInventory(Inventory.builder().product(product).quantity(5).build());
    }

    private Cart activeCart(CartItem... items) {
        Cart cart = Cart.builder().id(1L).user(user).status(CartStatus.ACTIVE)
                .items(new ArrayList<>(java.util.List.of(items))).build();
        when(cartRepository.findByUser_IdAndStatus(1L, CartStatus.ACTIVE)).thenReturn(Optional.of(cart));
        return cart;
    }

    @Test
    void addItem_newProduct_createsLineWithCurrentPrice() {
        activeCart();
        when(productRepository.findById(10L)).thenReturn(Optional.of(product));

        CartResponse result = cartService.addItem(1L, new AddCartItemRequest(10L, 2));

        assertThat(result.items()).hasSize(1);
        assertThat(result.items().get(0).quantity()).isEqualTo(2);
        assertThat(result.subtotal()).isEqualByComparingTo("200.00");
    }

    @Test
    void addItem_existingProduct_mergesQuantities() {
        CartItem existing = CartItem.builder().id(5L).product(product).quantity(2)
                .priceAtAdd(product.getPrice()).build();
        activeCart(existing);
        when(productRepository.findById(10L)).thenReturn(Optional.of(product));

        CartResponse result = cartService.addItem(1L, new AddCartItemRequest(10L, 3));

        assertThat(result.items()).hasSize(1);
        assertThat(result.items().get(0).quantity()).isEqualTo(5);
    }

    @Test
    void addItem_mergedQuantityOver100_throwsInvalidOperation() {
        CartItem existing = CartItem.builder().id(5L).product(product).quantity(90)
                .priceAtAdd(product.getPrice()).build();
        activeCart(existing);
        when(productRepository.findById(10L)).thenReturn(Optional.of(product));

        assertThatThrownBy(() -> cartService.addItem(1L, new AddCartItemRequest(10L, 20)))
                .isInstanceOf(InvalidOperationException.class);
    }

    @Test
    void addItem_disabledProduct_throwsProductDisabled() {
        activeCart();
        product.setEnabled(false);
        when(productRepository.findById(10L)).thenReturn(Optional.of(product));

        assertThatThrownBy(() -> cartService.addItem(1L, new AddCartItemRequest(10L, 1)))
                .isInstanceOf(ProductDisabledException.class);
    }

    @Test
    void addItem_missingProduct_throwsNotFound() {
        activeCart();
        when(productRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> cartService.addItem(1L, new AddCartItemRequest(99L, 1)))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void addItem_doesNotReduceStock() {
        activeCart();
        when(productRepository.findById(10L)).thenReturn(Optional.of(product));

        cartService.addItem(1L, new AddCartItemRequest(10L, 2));

        assertThat(product.getInventory().getQuantity()).isEqualTo(5);
    }
}
