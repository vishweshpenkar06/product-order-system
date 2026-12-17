package com.shopcore.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.shopcore.enums.CartIssueType;

import java.math.BigDecimal;

/** A single cart-validation finding. Null fields are omitted from JSON. */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record CartIssue(
        CartIssueType type,
        Long productId,
        String productName,
        Integer requested,
        Integer available,
        BigDecimal oldPrice,
        BigDecimal newPrice,
        boolean blocking) {

    public static CartIssue blocking(CartIssueType type, Long productId, String productName) {
        return new CartIssue(type, productId, productName, null, null, null, null, true);
    }

    public static CartIssue insufficientStock(Long productId, String productName, int requested, int available) {
        return new CartIssue(CartIssueType.INSUFFICIENT_STOCK, productId, productName,
                requested, available, null, null, true);
    }

    public static CartIssue priceChanged(Long productId, String productName, BigDecimal oldPrice, BigDecimal newPrice) {
        return new CartIssue(CartIssueType.PRICE_CHANGED, productId, productName,
                null, null, oldPrice, newPrice, false);
    }
}
