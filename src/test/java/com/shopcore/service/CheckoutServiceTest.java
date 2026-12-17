package com.shopcore.service;

import com.shopcore.dto.request.CheckoutRequest;
import com.shopcore.dto.response.CartIssue;
import com.shopcore.dto.response.CartValidationResponse;
import com.shopcore.dto.response.OrderResponse;
import com.shopcore.entity.*;
import com.shopcore.enums.*;
import com.shopcore.exception.*;
import com.shopcore.mapper.AddressMapper;
import com.shopcore.mapper.OrderMapper;
import com.shopcore.repository.AddressRepository;
import com.shopcore.repository.CartRepository;
import com.shopcore.repository.InventoryRepository;
import com.shopcore.repository.OrderRepository;
import com.shopcore.repository.ProductRepository;
import com.shopcore.repository.UserRepository;
import com.shopcore.util.OrderNumberGenerator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class CheckoutServiceTest {

    @Mock AddressRepository addressRepository;
    @Mock CartRepository cartRepository;
    @Mock InventoryRepository inventoryRepository;
    @Mock OrderRepository orderRepository;
    @Mock CartValidationService cartValidationService;
    @Mock PaymentService paymentService;
    @Mock ProductRepository productRepository;
    @Mock UserRepository userRepository;

    CheckoutService service;
    User user;
    Product product;
    Inventory inventory;
    Cart cart;
    Address address;

    @BeforeEach
    void setUp() {
        service = new CheckoutService(addressRepository, cartRepository, inventoryRepository, orderRepository,
                productRepository, userRepository,
                cartValidationService, paymentService, new OrderNumberGenerator(),
                new AddressMapper(), new OrderMapper());
        when(productRepository.findAllById(any())).thenAnswer(inv -> List.of(product));
        user = User.builder().id(1L).name("Asha").email("asha@example.com").build();
        product = Product.builder().id(10L).name("Mouse").sku("MOU-1")
                .price(new BigDecimal("100.00")).enabled(true).build();
        inventory = Inventory.builder().id(1L).product(product).quantity(5).version(0L).build();
        product.setInventory(inventory);
        CartItem item = CartItem.builder().id(3L).product(product).quantity(2)
                .priceAtAdd(new BigDecimal("100.00")).build();
        cart = Cart.builder().id(1L).user(user).status(CartStatus.ACTIVE)
                .items(new ArrayList<>(List.of(item))).build();
        address = Address.builder().id(9L).user(user).fullName("Asha").line1("1 Rd")
                .city("Pune").state("MH").postalCode("411001").country("India").phone("9876543210").build();

        when(addressRepository.findByIdAndUser_Id(9L, 1L)).thenReturn(Optional.of(address));
        when(cartRepository.findByUser_IdAndStatus(1L, CartStatus.ACTIVE)).thenReturn(Optional.of(cart));
        when(cartValidationService.validate(cart))
                .thenReturn(new CartValidationResponse(true, List.of(), new BigDecimal("200.00")));
        when(inventoryRepository.findAllByProductIdsForUpdate(any()))
                .thenReturn(List.of(inventory));
        when(orderRepository.existsByOrderNumber(any())).thenReturn(false);
        when(orderRepository.save(any(Order.class))).thenAnswer(inv -> inv.getArgument(0));
        when(paymentService.pay(any(), anyBoolean())).thenReturn(PaymentStatus.PAID);
    }

    private CheckoutRequest request(boolean fail) {
        return new CheckoutRequest(9L, PaymentMethod.MOCK_CARD, fail);
    }

    @Test
    void checkout_success_reducesStockCreatesOrderAndClosesCart() {
        OrderResponse result = service.checkout(1L, request(false));

        assertThat(result.status()).isEqualTo(OrderStatus.PLACED);
        assertThat(result.paymentStatus()).isEqualTo(PaymentStatus.PAID);
        assertThat(result.totalAmount()).isEqualByComparingTo("200.00");
        assertThat(result.items()).hasSize(1);
        assertThat(result.items().get(0).unitPrice()).isEqualByComparingTo("100.00");
        assertThat(inventory.getQuantity()).isEqualTo(3);
        assertThat(cart.getStatus()).isEqualTo(CartStatus.CHECKED_OUT);
    }

    @Test
    void checkout_insufficientStock_throws409AndChangesNothing() {
        inventory.setQuantity(1);
        when(cartValidationService.validate(cart)).thenReturn(new CartValidationResponse(false,
                List.of(CartIssue.insufficientStock(10L, "Mouse", 2, 1)), BigDecimal.ZERO));

        assertThatThrownBy(() -> service.checkout(1L, request(false)))
                .isInstanceOf(InsufficientInventoryException.class);
        assertThat(inventory.getQuantity()).isEqualTo(1);
        assertThat(cart.getStatus()).isEqualTo(CartStatus.ACTIVE);
        verify(orderRepository, never()).save(any());
    }

    @Test
    void checkout_emptyCart_throws422() {
        cart.setItems(new ArrayList<>());
        assertThatThrownBy(() -> service.checkout(1L, request(false)))
                .isInstanceOf(EmptyCartException.class);
    }

    @Test
    void checkout_disabledProductInCart_throws422EvenIfValidateSkipped() {
        when(cartValidationService.validate(cart)).thenReturn(new CartValidationResponse(false,
                List.of(CartIssue.blocking(CartIssueType.PRODUCT_DISABLED, 10L, "Mouse")), BigDecimal.ZERO));

        assertThatThrownBy(() -> service.checkout(1L, request(false)))
                .isInstanceOf(InvalidCartException.class);
        assertThat(inventory.getQuantity()).isEqualTo(5);
        verify(orderRepository, never()).save(any());
    }

    @Test
    void checkout_paymentFailure_throws402AndStockUnchanged() {
        when(paymentService.pay(any(), eq(true)))
                .thenThrow(new PaymentFailedException("Payment failed (simulated)"));

        assertThatThrownBy(() -> service.checkout(1L, request(true)))
                .isInstanceOf(PaymentFailedException.class);
        assertThat(inventory.getQuantity()).isEqualTo(5);
        assertThat(cart.getStatus()).isEqualTo(CartStatus.ACTIVE);
        verify(orderRepository, never()).save(any());
    }

    @Test
    void checkout_someoneElsesAddress_throws404() {
        when(addressRepository.findByIdAndUser_Id(9L, 1L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.checkout(1L, request(false)))
                .isInstanceOf(ResourceNotFoundException.class);
    }
}
