package com.shopcore.dto.response;

import java.math.BigDecimal;
import java.util.List;

public record CartValidationResponse(
        boolean valid,
        List<CartIssue> issues,
        BigDecimal subtotal) {
}
