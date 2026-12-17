package com.shopcore.service;

import com.shopcore.dto.response.CartIssue;
import com.shopcore.dto.response.CartValidationResponse;
import com.shopcore.entity.Cart;
import com.shopcore.entity.CartItem;
import com.shopcore.entity.Product;
import com.shopcore.enums.CartIssueType;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * Reports every problem in a cart (PRD F-13). Reads stock without locking —
 * checkout re-validates and re-checks under lock (INV-3).
 */
@Service
@Transactional(readOnly = true)
public class CartValidationService {

    public CartValidationResponse validate(Cart cart) {
        List<CartIssue> issues = new ArrayList<>();
        if (cart == null || cart.getItems() == null || cart.getItems().isEmpty()) {
            issues.add(CartIssue.blocking(CartIssueType.CART_EMPTY, null, null));
            return new CartValidationResponse(false, issues, BigDecimal.ZERO);
        }
        BigDecimal subtotal = BigDecimal.ZERO;
        for (CartItem item : cart.getItems()) {
            Product product = item.getProduct();
            if (product == null) {
                issues.add(CartIssue.blocking(CartIssueType.PRODUCT_NOT_FOUND, item.getProduct() == null ? null : product.getId(), null));
                continue;
            }
            subtotal = subtotal.add(product.getPrice().multiply(BigDecimal.valueOf(item.getQuantity())));
            if (!Boolean.TRUE.equals(product.getEnabled())) {
                issues.add(CartIssue.blocking(CartIssueType.PRODUCT_DISABLED, product.getId(), product.getName()));
            }
            int available = product.getInventory() == null || product.getInventory().getQuantity() == null
                    ? 0 : product.getInventory().getQuantity();
            if (item.getQuantity() > available) {
                issues.add(CartIssue.insufficientStock(product.getId(), product.getName(),
                        item.getQuantity(), available));
            }
            if (item.getPriceAtAdd() != null && item.getPriceAtAdd().compareTo(product.getPrice()) != 0) {
                issues.add(CartIssue.priceChanged(product.getId(), product.getName(),
                        item.getPriceAtAdd(), product.getPrice()));
            }
        }
        boolean valid = issues.stream().noneMatch(CartIssue::blocking);
        return new CartValidationResponse(valid, issues, subtotal);
    }
}
