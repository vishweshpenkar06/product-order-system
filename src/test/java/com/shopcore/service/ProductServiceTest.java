package com.shopcore.service;

import com.shopcore.dto.request.CreateProductRequest;
import com.shopcore.dto.request.UpdatePriceRequest;
import com.shopcore.entity.Category;
import com.shopcore.entity.Product;
import com.shopcore.exception.DuplicateResourceException;
import com.shopcore.exception.InvalidOperationException;
import com.shopcore.exception.ResourceNotFoundException;
import com.shopcore.mapper.ProductMapper;
import com.shopcore.repository.CategoryRepository;
import com.shopcore.repository.InventoryRepository;
import com.shopcore.repository.ProductRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.data.domain.PageRequest;

import java.math.BigDecimal;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ProductServiceTest {

    @Mock ProductRepository productRepository;
    @Mock CategoryRepository categoryRepository;
    @Mock InventoryRepository inventoryRepository;
    @Mock InventoryService inventoryService;

    ProductService service;
    Product disabled;

    @BeforeEach
    void setUp() {
        service = new ProductService(productRepository, categoryRepository, inventoryRepository,
                inventoryService, new ProductMapper());
        Category category = Category.builder().id(1L).name("Electronics").build();
        disabled = Product.builder().id(5L).name("Old").sku("OLD-1")
                .price(new BigDecimal("10.00")).category(category).enabled(false).build();
        when(productRepository.findById(5L)).thenReturn(Optional.of(disabled));
    }

    @Test
    void getPublicById_disabledProduct_throwsNotFound() {
        assertThatThrownBy(() -> service.getPublicById(5L))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void create_duplicateSku_throwsDuplicate() {
        when(categoryRepository.findById(1L)).thenReturn(Optional.of(
                Category.builder().id(1L).name("Electronics").build()));
        when(productRepository.existsBySkuIgnoreCase("MOU-1")).thenReturn(true);

        var request = new CreateProductRequest("Mouse", "x", "MOU-1",
                new BigDecimal("10.00"), 1L, 5, true);
        assertThatThrownBy(() -> service.create(request))
                .isInstanceOf(DuplicateResourceException.class);
    }

    @Test
    void searchAdmin_invalidStatus_throwsInvalidOperation() {
        assertThatThrownBy(() -> service.searchAdmin("BOGUS", null, null, PageRequest.of(0, 10)))
                .isInstanceOf(InvalidOperationException.class);
    }

    @Test
    void updatePrice_changesPrice() {
        when(productRepository.save(any())).thenAnswer(i -> i.getArgument(0));
        var result = service.updatePrice(5L, new UpdatePriceRequest(new BigDecimal("12.50")));
        assertThat(result.price()).isEqualByComparingTo("12.50");
    }
}
