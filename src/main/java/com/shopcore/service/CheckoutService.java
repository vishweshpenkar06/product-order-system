package com.shopcore.service;

import com.shopcore.dto.request.CheckoutRequest;
import com.shopcore.dto.response.CartIssue;
import com.shopcore.dto.response.CartValidationResponse;
import com.shopcore.dto.response.OrderResponse;
import com.shopcore.entity.*;
import com.shopcore.enums.CartIssueType;
import com.shopcore.enums.CartStatus;
import com.shopcore.enums.OrderStatus;
import com.shopcore.enums.PaymentStatus;
import com.shopcore.exception.EmptyCartException;
import com.shopcore.exception.InsufficientInventoryException;
import com.shopcore.exception.InvalidCartException;
import com.shopcore.exception.PaymentFailedException;
import com.shopcore.exception.ResourceNotFoundException;
import com.shopcore.mapper.AddressMapper;
import com.shopcore.mapper.OrderMapper;
import com.shopcore.repository.AddressRepository;
import com.shopcore.repository.CartRepository;
import com.shopcore.repository.InventoryRepository;
import com.shopcore.repository.OrderRepository;
import com.shopcore.util.OrderNumberGenerator;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Checkout algorithm (TRD §6) — a single transaction:
 * address → active cart → mandatory cart validation → pessimistic inventory locks
 * (ascending product-id order) → stock check → build order with price snapshots →
 * simulated payment → decrement stock only now → save order + close cart.
 * Any exception (422/409/402) rolls everything back: no order, no stock change, cart intact.
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CheckoutService {

    private final AddressRepository addressRepository;
    private final CartRepository cartRepository;
    private final InventoryRepository inventoryRepository;
    private final OrderRepository orderRepository;
    private final CartValidationService cartValidationService;
    private final PaymentService paymentService;
    private final OrderNumberGenerator orderNumberGenerator;
    private final AddressMapper addressMapper;
    private final OrderMapper orderMapper;

    @Transactional
    public OrderResponse checkout(Long userId, CheckoutRequest request) {
        Address address = addressRepository.findByIdAndUser_Id(request.addressId(), userId)
                .orElseThrow(() -> new ResourceNotFoundException("Address", request.addressId()));

        Cart cart = cartRepository.findByUser_IdAndStatus(userId, CartStatus.ACTIVE)
                .orElseThrow(EmptyCartException::new);
        if (cart.getItems() == null || cart.getItems().isEmpty()) {
            throw new EmptyCartException();
        }

        // Mandatory internal validation (INV-3): client cannot skip /cart/validate.
        CartValidationResponse validation = cartValidationService.validate(cart);
        List<CartIssue> blocking = validation.issues().stream()
                .filter(i -> i.type() == CartIssueType.PRODUCT_DISABLED
                        || i.type() == CartIssueType.PRODUCT_NOT_FOUND)
                .toList();
        if (!blocking.isEmpty()) {
            throw new InvalidCartException(blocking);
        }

        // Lock inventory rows in ascending product-id order (deadlock-free).
        List<Long> productIds = cart.getItems().stream()
                .map(i -> i.getProduct().getId())
                .sorted()
                .toList();
        List<Inventory> inventories = inventoryRepository.findAllByProductIdsForUpdate(productIds);
        Map<Long, Inventory> byProductId = inventories.stream()
                .collect(Collectors.toMap(i -> i.getProduct().getId(), Function.identity()));

        // Stock check against the locked rows.
        List<InsufficientInventoryException.StockShortage> shortages = cart.getItems().stream()
                .filter(item -> {
                    Inventory inv = byProductId.get(item.getProduct().getId());
                    int available = inv == null ? 0 : inv.getQuantity();
                    return item.getQuantity() > available;
                })
                .map(item -> {
                    Inventory inv = byProductId.get(item.getProduct().getId());
                    int available = inv == null ? 0 : inv.getQuantity();
                    return new InsufficientInventoryException.StockShortage(
                            item.getProduct().getId(), item.getProduct().getName(),
                            item.getQuantity(), available);
                })
                .toList();
        if (!shortages.isEmpty()) {
            throw new InsufficientInventoryException(shortages);
        }

        // Build order in memory with price/name/SKU snapshots (BR-4/BR-5).
        Order order = Order.builder()
                .orderNumber(uniqueOrderNumber())
                .user(cart.getUser())
                .status(OrderStatus.PLACED)
                .paymentMethod(request.paymentMethod())
                .paymentStatus(PaymentStatus.PENDING)
                .shippingAddress(addressMapper.toResponse(address).toShippingText())
                .placedAt(Instant.now())
                .build();
        BigDecimal total = BigDecimal.ZERO;
        for (CartItem item : cart.getItems()) {
            Product product = item.getProduct();
            BigDecimal lineTotal = product.getPrice().multiply(BigDecimal.valueOf(item.getQuantity()));
            total = total.add(lineTotal);
            order.getItems().add(OrderItem.builder()
                    .order(order)
                    .product(product)
                    .productName(product.getName())
                    .sku(product.getSku())
                    .unitPrice(product.getPrice())
                    .quantity(item.getQuantity())
                    .lineTotal(lineTotal)
                    .build());
        }
        order.setTotalAmount(total);

        // Payment simulation happens BEFORE stock is touched; failure → rollback all.
        PaymentStatus paymentStatus = paymentService.pay(request.paymentMethod(),
                Boolean.TRUE.equals(request.simulatePaymentFailure()));
        order.setPaymentStatus(paymentStatus);

        // Only now (payment succeeded) reduce inventory (INV-1).
        for (CartItem item : cart.getItems()) {
            Inventory inv = byProductId.get(item.getProduct().getId());
            inv.setQuantity(inv.getQuantity() - item.getQuantity());
        }

        Order saved = orderRepository.save(order);
        cart.setStatus(CartStatus.CHECKED_OUT);
        log.info("Checkout success user={} order={} total={}", userId, saved.getOrderNumber(), total);
        return orderMapper.toResponse(saved);
    }

    private String uniqueOrderNumber() {
        for (int attempt = 0; attempt < 10; attempt++) {
            String candidate = orderNumberGenerator.generate();
            if (!orderRepository.existsByOrderNumber(candidate)) {
                return candidate;
            }
        }
        throw new IllegalStateException("Could not generate a unique order number");
    }
}
