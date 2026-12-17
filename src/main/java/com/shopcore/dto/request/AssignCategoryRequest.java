package com.shopcore.dto.request;

import jakarta.validation.constraints.NotNull;

public record AssignCategoryRequest(@NotNull Long categoryId) {
}
