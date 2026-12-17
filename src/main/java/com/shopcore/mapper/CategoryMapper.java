package com.shopcore.mapper;

import com.shopcore.dto.response.CategoryResponse;
import com.shopcore.entity.Category;
import org.springframework.stereotype.Component;

@Component
public class CategoryMapper {
    public CategoryResponse toResponse(Category category) {
        return new CategoryResponse(category.getId(), category.getName(), category.getDescription());
    }
}
