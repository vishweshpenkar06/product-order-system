package com.shopcore.service;

import com.shopcore.dto.request.CategoryRequest;
import com.shopcore.dto.response.CategoryResponse;
import com.shopcore.entity.Category;
import com.shopcore.exception.DuplicateResourceException;
import com.shopcore.exception.InvalidOperationException;
import com.shopcore.exception.ResourceNotFoundException;
import com.shopcore.mapper.CategoryMapper;
import com.shopcore.repository.CategoryRepository;
import com.shopcore.repository.ProductRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CategoryService {

    private final CategoryRepository categoryRepository;
    private final ProductRepository productRepository;
    private final CategoryMapper categoryMapper;

    public List<CategoryResponse> list() {
        return categoryRepository.findAll(Sort.by(Sort.Direction.ASC, "id")).stream()
                .map(categoryMapper::toResponse)
                .toList();
    }

    public CategoryResponse getById(Long id) {
        return categoryMapper.toResponse(getCategory(id));
    }

    public Category getCategory(Long id) {
        return categoryRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Category", id));
    }

    @Transactional
    public CategoryResponse create(CategoryRequest request) {
        if (categoryRepository.existsByNameIgnoreCase(request.name())) {
            throw new DuplicateResourceException("Category already exists: " + request.name());
        }
        Category saved = categoryRepository.save(Category.builder()
                .name(request.name()).description(request.description()).build());
        return categoryMapper.toResponse(saved);
    }

    @Transactional
    public CategoryResponse update(Long id, CategoryRequest request) {
        Category category = getCategory(id);
        if (!category.getName().equalsIgnoreCase(request.name())
                && categoryRepository.existsByNameIgnoreCase(request.name())) {
            throw new DuplicateResourceException("Category already exists: " + request.name());
        }
        category.setName(request.name());
        category.setDescription(request.description());
        return categoryMapper.toResponse(category);
    }

    /** Deleting a category that still has products is rejected (BR-7). */
    @Transactional
    public void delete(Long id) {
        Category category = getCategory(id);
        if (productRepository.countByCategoryId(id) > 0) {
            throw new InvalidOperationException("Category still has products and cannot be deleted");
        }
        categoryRepository.delete(category);
    }
}
