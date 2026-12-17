package com.shopcore.controller;

import com.shopcore.dto.response.AdminProductResponse;
import com.shopcore.service.ProductService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "Admin - Products", description = "Inventory views (ADMIN+)")
@RestController
@RequestMapping("/api/v1/admin/inventory")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class AdminInventoryController {

    private final ProductService productService;

    /** N-3: low-stock listing, lowest quantity first. */
    @Operation(summary = "Low-stock products at or below threshold (default 5)")
    @GetMapping("/low-stock")
    public List<AdminProductResponse> lowStock(@RequestParam(defaultValue = "5") int threshold) {
        return productService.lowStock(threshold);
    }
}
