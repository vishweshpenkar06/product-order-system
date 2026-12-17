package com.shopcore.service;

import com.shopcore.dto.request.*;
import com.shopcore.dto.response.AdminProductResponse;
import com.shopcore.dto.response.PageResponse;
import com.shopcore.dto.response.ProductResponse;
import com.shopcore.entity.Category;
import com.shopcore.entity.Inventory;
import com.shopcore.entity.Product;
import com.shopcore.exception.DuplicateResourceException;
import com.shopcore.exception.InvalidOperationException;
import com.shopcore.exception.ResourceNotFoundException;
import com.shopcore.mapper.ProductMapper;
import com.shopcore.repository.CategoryRepository;
import com.shopcore.repository.InventoryRepository;
import com.shopcore.repository.ProductRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ProductService {

    private static final List<String> SORTABLE_FIELDS = List.of("name", "price", "createdAt");

    private final ProductRepository productRepository;
    private final CategoryRepository categoryRepository;
    private final InventoryRepository inventoryRepository;
    private final InventoryService inventoryService;
    private final ProductMapper productMapper;

    // ---------- public (storefront) ----------

    /** Enabled products only, optional category/search filters (PRD F-10). */
    public PageResponse<ProductResponse> searchPublic(Long categoryId, String q, Pageable pageable) {
        Page<Product> page = productRepository.search(true, categoryId, emptyToNull(q), pageable);
        return PageResponse.from(page, page.getContent().stream().map(productMapper::toResponse).toList());
    }

    /** Disabled products look exactly like missing ones to shoppers (404). */
    public ProductResponse getPublicById(Long id) {
        Product product = getProduct(id);
        if (!Boolean.TRUE.equals(product.getEnabled())) {
            throw new ResourceNotFoundException("Product", id);
        }
        return productMapper.toResponse(product);
    }

    // ---------- admin ----------

    public PageResponse<AdminProductResponse> searchAdmin(String status, Long categoryId, String q, Pageable pageable) {
        Boolean enabled = parseStatus(status);
        Page<Product> page = productRepository.search(enabled, categoryId, emptyToNull(q), pageable);
        return PageResponse.from(page, page.getContent().stream().map(productMapper::toAdminResponse).toList());
    }

    public AdminProductResponse getAdminById(Long id) {
        return productMapper.toAdminResponse(getProduct(id));
    }

    /** Creates Product + Inventory atomically in one transaction. */
    @Transactional
    public AdminProductResponse create(CreateProductRequest request) {
        Category category = categoryRepository.findById(request.categoryId())
                .orElseThrow(() -> new ResourceNotFoundException("Category", request.categoryId()));
        if (productRepository.existsBySkuIgnoreCase(request.sku())) {
            throw new DuplicateResourceException("SKU already exists: " + request.sku());
        }
        Product product = Product.builder()
                .name(request.name())
                .description(request.description())
                .sku(request.sku())
                .price(request.price())
                .category(category)
                .enabled(request.enabled() == null || request.enabled())
                .build();
        Product saved = productRepository.save(product);
        Inventory inventory = inventoryRepository.saveAndFlush(Inventory.builder()
                .product(saved)
                .quantity(request.initialStock())
                .version(0L)
                .build());
        saved.setInventory(inventory);
        return productMapper.toAdminResponse(saved);
    }

    @Transactional
    public AdminProductResponse updateDetails(Long id, UpdateProductRequest request) {
        Product product = getProduct(id);
        if (request.name() != null) {
            product.setName(request.name());
        }
        if (request.description() != null) {
            product.setDescription(request.description());
        }
        if (request.sku() != null && !product.getSku().equalsIgnoreCase(request.sku())
                && productRepository.existsBySkuIgnoreCase(request.sku())) {
            throw new DuplicateResourceException("SKU already exists: " + request.sku());
        }
        if (request.sku() != null) {
            product.setSku(request.sku());
        }
        return productMapper.toAdminResponse(product);
    }

    @Transactional
    public AdminProductResponse updatePrice(Long id, UpdatePriceRequest request) {
        Product product = getProduct(id);
        product.setPrice(request.price());
        return productMapper.toAdminResponse(product);
    }

    @Transactional
    public AdminProductResponse updateInventory(Long id, UpdateInventoryRequest request) {
        getProduct(id);
        inventoryService.updateInventory(id, request);
        Product product = getProduct(id);
        return productMapper.toAdminResponse(product);
    }

    @Transactional
    public AdminProductResponse updateStatus(Long id, UpdateStatusRequest request) {
        Product product = getProduct(id);
        product.setEnabled(request.enabled());
        return productMapper.toAdminResponse(product);
    }

    @Transactional
    public AdminProductResponse assignCategory(Long id, AssignCategoryRequest request) {
        Product product = getProduct(id);
        Category category = categoryRepository.findById(request.categoryId())
                .orElseThrow(() -> new ResourceNotFoundException("Category", request.categoryId()));
        product.setCategory(category);
        return productMapper.toAdminResponse(product);
    }

    /** N-3: products at or below the given stock threshold, lowest stock first. */
    public List<AdminProductResponse> lowStock(int threshold) {
        return inventoryService.lowStockInventories(threshold).stream()
                .map(inv -> productMapper.toAdminResponse(inv.getProduct()))
                .toList();
    }

    // ---------- helpers ----------

    public Product getProduct(Long id) {
        return productRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Product", id));
    }

    /** Builds a Pageable with a whitelisted sort field (prevents invalid sort-property 500s). */
    public Pageable pageable(int page, int size, String sort) {
        Sort.Direction direction = Sort.Direction.DESC;
        String field = "createdAt";
        if (sort != null && !sort.isBlank()) {
            String[] parts = sort.split(",");
            if (SORTABLE_FIELDS.contains(parts[0].trim())) {
                field = parts[0].trim();
            }
            if (parts.length > 1 && parts[1].trim().equalsIgnoreCase("asc")) {
                direction = Sort.Direction.ASC;
            }
        }
        return PageRequest.of(page, size, Sort.by(direction, field));
    }

    private Boolean parseStatus(String status) {
        if (status == null || status.isBlank() || status.equalsIgnoreCase("ALL")) {
            return null;
        }
        return switch (status.toUpperCase(Locale.ROOT)) {
            case "ENABLED" -> Boolean.TRUE;
            case "DISABLED" -> Boolean.FALSE;
            default -> throw new InvalidOperationException("status must be ALL, ENABLED or DISABLED");
        };
    }

    private String emptyToNull(String value) {
        // Empty string (not null): JPQL concat('%', :q, '%') with a null param
        // gets bytea-typed by PostgreSQL and lower(bytea) does not exist.
        return value == null || value.isBlank() ? "" : value;
    }
}
