package com.shopcore.service;

import com.shopcore.dto.request.AddCartItemRequest;
import com.shopcore.dto.request.UpdateCartItemRequest;
import com.shopcore.dto.response.CartResponse;
import com.shopcore.entity.Cart;
import com.shopcore.entity.CartItem;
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
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

/**
 * One ACTIVE cart per user, created lazily. Adding to cart never reserves or
 * reduces stock (INV-5); adding the same product merges quantities (cap 100).
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CartService {

    public static final int MAX_QUANTITY_PER_LINE = 100;

    private final CartRepository cartRepository;
    private final ProductRepository productRepository;
    private final UserRepository userRepository;
    private final CartMapper cartMapper;

    @Transactional
    public CartResponse getCart(Long userId) {
        return cartMapper.toResponse(getOrCreateActiveCart(userId));
    }

    public Optional<Cart> loadActiveCart(Long userId) {
        return cartRepository.findByUser_IdAndStatus(userId, CartStatus.ACTIVE);
    }

    @Transactional
    public Cart getOrCreateActiveCart(Long userId) {
        return cartRepository.findByUser_IdAndStatus(userId, CartStatus.ACTIVE)
                .orElseGet(() -> {
                    User user = userRepository.findById(userId)
                            .orElseThrow(() -> new ResourceNotFoundException("User", userId));
                    return cartRepository.save(Cart.builder()
                            .user(user).status(CartStatus.ACTIVE).build());
                });
    }

    @Transactional
    public CartResponse addItem(Long userId, AddCartItemRequest request) {
        Cart cart = getOrCreateActiveCart(userId);
        Product product = productRepository.findById(request.productId())
                .orElseThrow(() -> new ResourceNotFoundException("Product", request.productId()));
        if (!Boolean.TRUE.equals(product.getEnabled())) {
            throw new ProductDisabledException("Product is disabled: " + product.getId());
        }
        Optional<CartItem> existing = cart.getItems().stream()
                .filter(i -> i.getProduct().getId().equals(product.getId()))
                .findFirst();
        if (existing.isPresent()) {
            int merged = existing.get().getQuantity() + request.quantity();
            if (merged > MAX_QUANTITY_PER_LINE) {
                throw new InvalidOperationException("quantity must not exceed 100");
            }
            existing.get().setQuantity(merged);
        } else {
            cart.getItems().add(CartItem.builder()
                    .cart(cart)
                    .product(product)
                    .quantity(request.quantity())
                    .priceAtAdd(product.getPrice())
                    .build());
        }
        cartRepository.flush();
        return cartMapper.toResponse(cart);
    }

    @Transactional
    public CartResponse updateItem(Long userId, Long itemId, UpdateCartItemRequest request) {
        Cart cart = getOrCreateActiveCart(userId);
        CartItem item = findItem(cart, itemId);
        item.setQuantity(request.quantity());
        return cartMapper.toResponse(cart);
    }

    @Transactional
    public CartResponse removeItem(Long userId, Long itemId) {
        Cart cart = getOrCreateActiveCart(userId);
        cart.getItems().remove(findItem(cart, itemId));
        return cartMapper.toResponse(cart);
    }

    @Transactional
    public void clearCart(Long userId) {
        Cart cart = getOrCreateActiveCart(userId);
        cart.getItems().clear();
    }

    private CartItem findItem(Cart cart, Long itemId) {
        return cart.getItems().stream()
                .filter(i -> itemId.equals(i.getId()))
                .findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("Cart item", itemId));
    }
}
