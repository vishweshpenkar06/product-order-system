package com.shopcore.service;

import com.shopcore.dto.response.OrderResponse;
import com.shopcore.dto.response.PageResponse;
import com.shopcore.entity.Inventory;
import com.shopcore.entity.Order;
import com.shopcore.entity.OrderItem;
import com.shopcore.enums.OrderStatus;
import com.shopcore.exception.InvalidOperationException;
import com.shopcore.exception.ResourceNotFoundException;
import com.shopcore.mapper.OrderMapper;
import com.shopcore.repository.InventoryRepository;
import com.shopcore.repository.OrderRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class OrderService {

    private final OrderRepository orderRepository;
    private final InventoryRepository inventoryRepository;
    private final OrderMapper orderMapper;

    public PageResponse<OrderResponse> myOrders(Long userId, Pageable pageable) {
        Page<Order> page = orderRepository.findByUser_IdOrderByPlacedAtDesc(userId, pageable);
        return PageResponse.from(page, page.getContent().stream().map(orderMapper::toResponse).toList());
    }

    public OrderResponse myOrder(Long userId, Long id) {
        return orderMapper.toResponse(orderRepository.findByIdAndUser_Id(id, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Order", id)));
    }

    public PageResponse<OrderResponse> allOrders(Long userId, OrderStatus status,
                                                 Instant from, Instant to, Pageable pageable) {
        // Sentinels instead of null Instants: a null JDBC parameter here has no
        // type PostgreSQL can infer ("could not determine data type of parameter").
        Instant effectiveFrom = from == null ? Instant.parse("1970-01-01T00:00:00Z") : from;
        Instant effectiveTo = to == null ? Instant.parse("9999-12-31T00:00:00Z") : to;
        Page<Order> page = orderRepository.searchAll(userId, status, effectiveFrom, effectiveTo, pageable);
        return PageResponse.from(page, page.getContent().stream().map(orderMapper::toResponse).toList());
    }

    public OrderResponse getAny(Long id) {
        return orderMapper.toResponse(getOrder(id));
    }

    /**
     * N-1: cancel a PLACED order and restore its inventory under the same
     * ordered pessimistic locks used by checkout.
     */
    @Transactional
    public OrderResponse cancelOrder(Long userId, Long id) {
        Order order = orderRepository.findByIdAndUser_Id(id, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Order", id));
        if (order.getStatus() != OrderStatus.PLACED) {
            throw new InvalidOperationException("Only PLACED orders can be cancelled");
        }
        List<Long> productIds = order.getItems().stream()
                .map(i -> i.getProduct().getId()).sorted().toList();
        Map<Long, Inventory> byProductId = inventoryRepository.findAllByProductIdsForUpdate(productIds).stream()
                .collect(Collectors.toMap(i -> i.getProduct().getId(), Function.identity()));
        for (OrderItem item : order.getItems()) {
            Inventory inv = byProductId.get(item.getProduct().getId());
            if (inv != null) {
                inv.setQuantity(inv.getQuantity() + item.getQuantity());
            }
        }
        order.setStatus(OrderStatus.CANCELLED);
        return orderMapper.toResponse(order);
    }

    private Order getOrder(Long id) {
        return orderRepository.findByIdWithItems(id)
                .orElseThrow(() -> new ResourceNotFoundException("Order", id));
    }
}
