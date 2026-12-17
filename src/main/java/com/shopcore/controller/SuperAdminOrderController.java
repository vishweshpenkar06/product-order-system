package com.shopcore.controller;

import com.shopcore.dto.response.OrderResponse;
import com.shopcore.dto.response.PageResponse;
import com.shopcore.enums.OrderStatus;
import com.shopcore.service.OrderService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;

@Tag(name = "Super Admin - Orders", description = "All orders across users (SUPER_ADMIN only)")
@RestController
@RequestMapping("/api/v1/super-admin/orders")
@RequiredArgsConstructor
@PreAuthorize("hasRole('SUPER_ADMIN')")
@Validated
public class SuperAdminOrderController {

    private final OrderService orderService;

    @Operation(summary = "All orders, filter by userId/status/from/to")
    @GetMapping
    public PageResponse<OrderResponse> all(
            @RequestParam(required = false) Long userId,
            @RequestParam(required = false) OrderStatus status,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "10") @Min(1) @Max(100) int size) {
        var pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "placedAt"));
        return orderService.allOrders(userId, status, from, to, pageable);
    }

    @Operation(summary = "Any order detail")
    @GetMapping("/{id}")
    public OrderResponse get(@PathVariable Long id) {
        return orderService.getAny(id);
    }
}
