package com.shopcore.dto.response;

import java.math.BigDecimal;
import java.time.Instant;

public record AdminProductResponse(
        Long id,
        String name,
        String description,
        String sku,
        BigDecimal price,
        Long categoryId,
        String categoryName,
        Boolean enabled,
        Integer availableQuantity,
        Instant createdAt,
        Instant updatedAt) {
}
