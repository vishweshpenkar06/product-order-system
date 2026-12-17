package com.shopcore.controller;

import com.shopcore.dto.request.*;
import com.shopcore.dto.response.AdminProductResponse;
import com.shopcore.dto.response.PageResponse;
import com.shopcore.service.ProductService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.net.URI;

@Tag(name = "Admin - Products", description = "Product & inventory management (ADMIN+)")
@RestController
@RequestMapping("/api/v1/admin/products")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
@Validated
public class AdminProductController {

    private final ProductService productService;

    @Operation(summary = "List all products incl. disabled (status=ALL|ENABLED|DISABLED)")
    @GetMapping
    public PageResponse<AdminProductResponse> list(
            @RequestParam(defaultValue = "ALL") String status,
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "10") @Min(1) @Max(100) int size,
            @RequestParam(required = false) String sort) {
        return productService.searchAdmin(status, categoryId, q, productService.pageable(page, size, sort));
    }

    @Operation(summary = "Create product with initial stock")
    @PostMapping
    public ResponseEntity<AdminProductResponse> create(@Valid @RequestBody CreateProductRequest request) {
        AdminProductResponse created = productService.create(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .location(URI.create("/api/v1/admin/products/" + created.id()))
                .body(created);
    }

    @Operation(summary = "Update product details (name/description/sku)")
    @PutMapping("/{id}")
    public AdminProductResponse update(@PathVariable Long id, @Valid @RequestBody UpdateProductRequest request) {
        return productService.updateDetails(id, request);
    }

    @Operation(summary = "Change price")
    @PatchMapping("/{id}/price")
    public AdminProductResponse updatePrice(@PathVariable Long id, @Valid @RequestBody UpdatePriceRequest request) {
        return productService.updatePrice(id, request);
    }

    @Operation(summary = "Set/adjust inventory (never below 0)")
    @PatchMapping("/{id}/inventory")
    public AdminProductResponse updateInventory(@PathVariable Long id,
                                                @Valid @RequestBody UpdateInventoryRequest request) {
        return productService.updateInventory(id, request);
    }

    @Operation(summary = "Enable/disable product")
    @PatchMapping("/{id}/status")
    public AdminProductResponse updateStatus(@PathVariable Long id, @Valid @RequestBody UpdateStatusRequest request) {
        return productService.updateStatus(id, request);
    }

    @Operation(summary = "Assign/change category")
    @PatchMapping("/{id}/category")
    public AdminProductResponse assignCategory(@PathVariable Long id,
                                               @Valid @RequestBody AssignCategoryRequest request) {
        return productService.assignCategory(id, request);
    }
}
