package com.shopcore.dto.response;

/** One field-level validation failure. */
public record FieldErrorDetail(String field, String message, String rejectedValue) {
}
