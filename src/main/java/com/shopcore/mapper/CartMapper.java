package com.shopcore.mapper;

import com.shopcore.dto.response.CartItemResponse;
import com.shopcore.dto.response.CartResponse;
import com.shopcore.entity.Cart;
import com.shopcore.entity.CartItem;
import com.shopcore.entity.Product;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.List;

@Component
public class CartMapper {

    public CartResponse toResponse(Cart cart) {
        List<CartItemResponse> items = cart.getItems().stream().map(this::toItemResponse).toList();
        BigDecimal subtotal = items.stream().map(CartItemResponse::lineTotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        int totalItems = items.stream().mapToInt(CartItemResponse::quantity).sum();
        return new CartResponse(cart.getId(), items, subtotal, totalItems);
    }

    public CartItemResponse toItemResponse(CartItem item) {
        Product product = item.getProduct();
        BigDecimal unitPrice = product.getPrice();
        BigDecimal lineTotal = unitPrice.multiply(BigDecimal.valueOf(item.getQuantity()));
        int available = product.getInventory() == null || product.getInventory().getQuantity() == null
                ? 0 : product.getInventory().getQuantity();
        return new CartItemResponse(item.getId(), product.getId(), product.getName(),
                unitPrice, item.getQuantity(), lineTotal, available, product.getEnabled());
    }
}
