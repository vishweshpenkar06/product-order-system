package com.shopcore.controller;

import com.shopcore.dto.request.AddCartItemRequest;
import com.shopcore.dto.request.UpdateCartItemRequest;
import com.shopcore.dto.response.CartResponse;
import com.shopcore.dto.response.CartValidationResponse;
import com.shopcore.entity.Cart;
import com.shopcore.service.CartService;
import com.shopcore.service.CartValidationService;
import com.shopcore.util.SecurityUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@Tag(name = "Cart", description = "Cart management and pre-payment validation")
@RestController
@RequestMapping("/api/v1/cart")
@RequiredArgsConstructor
public class CartController {

    private final CartService cartService;
    private final CartValidationService cartValidationService;

    @Operation(summary = "View my cart (created lazily)")
    @GetMapping
    public CartResponse getCart() {
        return cartService.getCart(SecurityUtils.currentUserId());
    }

    @Operation(summary = "Add item to cart (merges quantity, no stock reserved)")
    @PostMapping("/items")
    public CartResponse addItem(@Valid @RequestBody AddCartItemRequest request) {
        return cartService.addItem(SecurityUtils.currentUserId(), request);
    }

    @Operation(summary = "Update line quantity")
    @PutMapping("/items/{itemId}")
    public CartResponse updateItem(@PathVariable Long itemId,
                                   @Valid @RequestBody UpdateCartItemRequest request) {
        return cartService.updateItem(SecurityUtils.currentUserId(), itemId, request);
    }

    @Operation(summary = "Remove cart line")
    @DeleteMapping("/items/{itemId}")
    public CartResponse removeItem(@PathVariable Long itemId) {
        return cartService.removeItem(SecurityUtils.currentUserId(), itemId);
    }

    @Operation(summary = "Clear cart")
    @DeleteMapping
    public ResponseEntity<Void> clear() {
        cartService.clearCart(SecurityUtils.currentUserId());
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Validate cart before payment (reports every issue)")
    @PostMapping("/validate")
    public CartValidationResponse validate() {
        Long userId = SecurityUtils.currentUserId();
        Cart cart = cartService.loadActiveCart(userId).orElse(null);
        return cartValidationService.validate(cart);
    }
}
