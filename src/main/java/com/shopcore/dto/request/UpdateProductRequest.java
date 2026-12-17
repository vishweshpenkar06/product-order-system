package com.shopcore.dto.request;

import jakarta.validation.constraints.Size;

/** Partial product update; null fields are left unchanged. */
public record UpdateProductRequest(
        @Size(max = 150) String name,
        @Size(max = 2000) String description,
        @Size(max = 50) String sku) {
}
