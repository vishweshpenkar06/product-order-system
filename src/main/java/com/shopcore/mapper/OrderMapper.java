package com.shopcore.mapper;

import com.shopcore.dto.response.OrderItemResponse;
import com.shopcore.dto.response.OrderResponse;
import com.shopcore.entity.Order;
import com.shopcore.entity.OrderItem;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class OrderMapper {

    public OrderResponse toResponse(Order order) {
        List<OrderItemResponse> items = order.getItems().stream().map(this::toItemResponse).toList();
        return new OrderResponse(order.getId(), order.getOrderNumber(), order.getUser().getId(),
                order.getStatus(), order.getPaymentMethod(), order.getPaymentStatus(),
                order.getTotalAmount(), order.getShippingAddress(), items, order.getPlacedAt());
    }

    public OrderItemResponse toItemResponse(OrderItem item) {
        return new OrderItemResponse(item.getProduct().getId(), item.getProductName(), item.getSku(),
                item.getUnitPrice(), item.getQuantity(), item.getLineTotal());
    }
}
