package com.shopcore.controller;

import com.shopcore.dto.request.CheckoutRequest;
import com.shopcore.dto.response.OrderResponse;
import com.shopcore.dto.response.PageResponse;
import com.shopcore.service.CheckoutService;
import com.shopcore.service.OrderService;
import com.shopcore.util.SecurityUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.net.URI;

@Tag(name = "Orders", description = "Checkout and my orders")
@RestController
@RequestMapping("/api/v1/orders")
@RequiredArgsConstructor
@Validated
public class OrderController {

    private final CheckoutService checkoutService;
    private final OrderService orderService;

    @Operation(summary = "Checkout: validate cart, check inventory under lock, place order")
    @ApiResponses({@ApiResponse(responseCode = "201", description = "Order placed"),
            @ApiResponse(responseCode = "402", description = "PAYMENT_FAILED (rolled back)"),
            @ApiResponse(responseCode = "409", description = "INSUFFICIENT_INVENTORY"),
            @ApiResponse(responseCode = "422", description = "CART_EMPTY / INVALID_CART")})
    @PostMapping("/checkout")
    public ResponseEntity<OrderResponse> checkout(@Valid @RequestBody CheckoutRequest request) {
        OrderResponse created = checkoutService.checkout(SecurityUtils.currentUserId(), request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .location(URI.create("/api/v1/orders/" + created.id()))
                .body(created);
    }

    @Operation(summary = "My orders (newest first)")
    @GetMapping
    public PageResponse<OrderResponse> myOrders(
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "10") @Min(1) @Max(100) int size) {
        var pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "placedAt"));
        return orderService.myOrders(SecurityUtils.currentUserId(), pageable);
    }

    @Operation(summary = "My order detail")
    @GetMapping("/{id}")
    public OrderResponse myOrder(@PathVariable Long id) {
        return orderService.myOrder(SecurityUtils.currentUserId(), id);
    }

    @Operation(summary = "Cancel my PLACED order (restores stock)")
    @PostMapping("/{id}/cancel")
    public OrderResponse cancel(@PathVariable Long id) {
        return orderService.cancelOrder(SecurityUtils.currentUserId(), id);
    }
}
