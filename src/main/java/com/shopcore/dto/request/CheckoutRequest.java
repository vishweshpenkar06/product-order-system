package com.shopcore.dto.request;

import com.shopcore.enums.PaymentMethod;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

public record CheckoutRequest(
        @NotNull @Schema(example = "1") Long addressId,
        @NotNull @Schema(example = "MOCK_CARD") PaymentMethod paymentMethod,
        @Schema(example = "false") Boolean simulatePaymentFailure) {
}
