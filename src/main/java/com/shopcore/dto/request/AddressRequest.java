package com.shopcore.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record AddressRequest(
        @NotBlank @Schema(example = "Asha Rao") String fullName,
        @NotBlank @Schema(example = "12 MG Road") String line1,
        @Schema(example = "Near Metro") String line2,
        @NotBlank @Schema(example = "Mumbai") String city,
        @NotBlank @Schema(example = "Maharashtra") String state,
        @NotBlank @Pattern(regexp = "\\d{4,10}", message = "postalCode must be 4-10 digits")
        @Schema(example = "400001") String postalCode,
        @NotBlank @Schema(example = "India") String country,
        @NotBlank @Pattern(regexp = "^[0-9+\\-\\s]{7,20}$", message = "invalid phone number")
        @Schema(example = "9876543210") String phone,
        @Schema(example = "true") Boolean isDefault) {
}
