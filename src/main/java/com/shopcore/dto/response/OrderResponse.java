package com.shopcore.dto.response;

import com.shopcore.enums.OrderStatus;
import com.shopcore.enums.PaymentMethod;
import com.shopcore.enums.PaymentStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record OrderResponse(
        Long id,
        String orderNumber,
        Long userId,
        OrderStatus status,
        PaymentMethod paymentMethod,
        PaymentStatus paymentStatus,
        BigDecimal totalAmount,
        String shippingAddress,
        List<OrderItemResponse> items,
        Instant placedAt) {
}
