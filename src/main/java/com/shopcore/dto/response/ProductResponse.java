package com.shopcore.dto.response;

import java.math.BigDecimal;

public record ProductResponse(
        Long id,
        String name,
        String description,
        String sku,
        BigDecimal price,
        Long categoryId,
        String categoryName,
        Boolean enabled,
        Boolean inStock,
        Integer availableQuantity) {
}
