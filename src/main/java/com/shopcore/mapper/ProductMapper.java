package com.shopcore.mapper;

import com.shopcore.dto.response.AdminProductResponse;
import com.shopcore.dto.response.ProductResponse;
import com.shopcore.entity.Product;
import org.springframework.stereotype.Component;

@Component
public class ProductMapper {

    private int available(Product product) {
        return product.getInventory() == null || product.getInventory().getQuantity() == null
                ? 0 : product.getInventory().getQuantity();
    }

    /** Public/storefront view (available even for stock 0; visibility is the caller's job). */
    public ProductResponse toResponse(Product product) {
        int qty = available(product);
        return new ProductResponse(product.getId(), product.getName(), product.getDescription(),
                product.getSku(), product.getPrice(),
                product.getCategory().getId(), product.getCategory().getName(),
                product.getEnabled(), qty > 0, qty);
    }

    public AdminProductResponse toAdminResponse(Product product) {
        return new AdminProductResponse(product.getId(), product.getName(), product.getDescription(),
                product.getSku(), product.getPrice(),
                product.getCategory().getId(), product.getCategory().getName(),
                product.getEnabled(), available(product),
                product.getCreatedAt(), product.getUpdatedAt());
    }
}
