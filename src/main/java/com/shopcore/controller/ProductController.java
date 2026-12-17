package com.shopcore.controller;

import com.shopcore.dto.response.PageResponse;
import com.shopcore.dto.response.ProductResponse;
import com.shopcore.service.ProductService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

@Tag(name = "Catalog", description = "Public product browsing (enabled products only)")
@RestController
@RequestMapping("/api/v1/products")
@RequiredArgsConstructor
@Validated
public class ProductController {

    private final ProductService productService;

    @Operation(summary = "Search enabled products (filter by categoryId/q, sort=price,asc)")
    @GetMapping
    public PageResponse<ProductResponse> search(
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "10") @Min(1) @Max(100) int size,
            @RequestParam(required = false) String sort) {
        return productService.searchPublic(categoryId, q, productService.pageable(page, size, sort));
    }

    @Operation(summary = "Enabled product details")
    @GetMapping("/{id}")
    public ProductResponse get(@PathVariable Long id) {
        return productService.getPublicById(id);
    }
}
