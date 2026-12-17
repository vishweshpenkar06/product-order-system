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
import com.shopcore.exception.ResourceNotFoundException;
import com.shopcore.mapper.AddressMapper;
import com.shopcore.mapper.OrderMapper;
import com.shopcore.repository.AddressRepository;
import com.shopcore.repository.CartRepository;
import com.shopcore.repository.InventoryRepository;
import com.shopcore.repository.OrderRepository;
import com.shopcore.repository.ProductRepository;
import com.shopcore.repository.UserRepository;
import com.shopcore.util.OrderNumberGenerator;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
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
 *
 * <p>Concurrency note: the cart EntityGraph pre-loads {@code product.inventory} into the
 * persistence context with a quantity/@Version snapshot that is stale by the time a
 * lock-waiting transaction proceeds. We therefore extract the cart lines, clear the
 * persistence context, and only then take the row locks — the locked entities (and the
 * reloaded products) are fresh, so waiters see the reduced stock and fail cleanly with
 * 409 INSUFFICIENT_INVENTORY instead of an optimistic-lock error.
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
    private final ProductRepository productRepository;
    private final UserRepository userRepository;
    private final CartValidationService cartValidationService;
    private final PaymentService paymentService;
    private final OrderNumberGenerator orderNumberGenerator;
    private final AddressMapper addressMapper;
    private final OrderMapper orderMapper;

    @PersistenceContext
    private EntityManager entityManager;

    /** One cart line as plain data, extracted before the persistence context is cleared. */
    private record Line(Long productId, int quantity) {
    }

    @Transactional
    public OrderResponse checkout(Long userId, CheckoutRequest request) {
        Address address = addressRepository.findByIdAndUser_Id(request.addressId(), userId)
                .orElseThrow(() -> new ResourceNotFoundException("Address", request.addressId()));
        String shippingText = addressMapper.toResponse(address).toShippingText();

        Cart cart = cartRepository.findByUser_IdAndStatus(userId, CartStatus.ACTIVE)
                .orElseThrow(EmptyCartException::new);
        if (cart.getItems() == null || cart.getItems().isEmpty()) {
            throw new EmptyCartException();
        }
        Long cartId = cart.getId();
        User cartUser = cart.getUser();

        // Mandatory internal validation (INV-3): client cannot skip /cart/validate.
        CartValidationResponse validation = cartValidationService.validate(cart);
        List<CartIssue> blocking = validation.issues().stream()
                .filter(i -> i.type() == CartIssueType.PRODUCT_DISABLED
                        || i.type() == CartIssueType.PRODUCT_NOT_FOUND)
                .toList();
        if (!blocking.isEmpty()) {
            throw new InvalidCartException(blocking);
        }

        List<Line> lines = cart.getItems().stream()
                .map(i -> new Line(i.getProduct().getId(), i.getQuantity()))
                .toList();
        List<Long> productIds = lines.stream().map(Line::productId).sorted().toList();

        // Drop stale graph-loaded entities; everything below is freshly loaded/locked.
        if (entityManager != null) {
            entityManager.clear();
        }

        // Lock inventory rows in ascending product-id order (deadlock-free).
        List<Inventory> inventories = inventoryRepository.findAllByProductIdsForUpdate(productIds);
        Map<Long, Inventory> inventoryByProductId = inventories.stream()
                .collect(Collectors.toMap(i -> i.getProduct().getId(), Function.identity()));

        // Stock check against the locked, fresh rows.
        List<InsufficientInventoryException.StockShortage> shortages = lines.stream()
                .filter(line -> line.quantity() > available(inventoryByProductId, line.productId()))
                .map(line -> new InsufficientInventoryException.StockShortage(
                        line.productId(), null, line.quantity(), available(inventoryByProductId, line.productId())))
                .toList();
        if (shortages.isEmpty()) {
            // fall through to order building below
        } else {
            // Fill product names for the error details from the fresh products.
            Map<Long, Product> freshForNames = loadProducts(productIds);
            List<InsufficientInventoryException.StockShortage> named = shortages.stream()
                    .map(s -> new InsufficientInventoryException.StockShortage(s.productId(),
                            freshForNames.get(s.productId()).getName(), s.requested(), s.available()))
                    .toList();
            throw new InsufficientInventoryException(named);
        }

        Map<Long, Product> productsById = loadProducts(productIds);
        User orderUser = entityManager == null ? cartUser : userRepository.getReferenceById(userId);

        // Build order in memory with price/name/SKU snapshots (BR-4/BR-5).
        Order order = Order.builder()
                .orderNumber(uniqueOrderNumber())
                .user(orderUser)
                .status(OrderStatus.PLACED)
                .paymentMethod(request.paymentMethod())
                .paymentStatus(PaymentStatus.PENDING)
                .shippingAddress(shippingText)
                .placedAt(Instant.now())
                .build();
        BigDecimal total = BigDecimal.ZERO;
        for (Line line : lines) {
            Product product = productsById.get(line.productId());
            BigDecimal lineTotal = product.getPrice().multiply(BigDecimal.valueOf(line.quantity()));
            total = total.add(lineTotal);
            order.getItems().add(OrderItem.builder()
                    .order(order)
                    .product(product)
                    .productName(product.getName())
                    .sku(product.getSku())
                    .unitPrice(product.getPrice())
                    .quantity(line.quantity())
                    .lineTotal(lineTotal)
                    .build());
        }
        order.setTotalAmount(total);

        // Payment simulation happens BEFORE stock is touched; failure → rollback all.
        PaymentStatus paymentStatus = paymentService.pay(request.paymentMethod(),
                Boolean.TRUE.equals(request.simulatePaymentFailure()));
        order.setPaymentStatus(paymentStatus);

        // Only now (payment succeeded) reduce inventory (INV-1).
        for (Line line : lines) {
            Inventory inv = inventoryByProductId.get(line.productId());
            inv.setQuantity(inv.getQuantity() - line.quantity());
        }

        Order saved = orderRepository.save(order);
        Cart managedCart = entityManager == null ? cart
                : cartRepository.findById(cartId)
                        .orElseThrow(() -> new ResourceNotFoundException("Cart", cartId));
        managedCart.setStatus(CartStatus.CHECKED_OUT);
        log.info("Checkout success user={} order={} total={}", userId, saved.getOrderNumber(), total);
        return orderMapper.toResponse(saved);
    }

    private int available(Map<Long, Inventory> byProductId, Long productId) {
        Inventory inv = byProductId.get(productId);
        return inv == null ? 0 : inv.getQuantity();
    }

    private Map<Long, Product> loadProducts(List<Long> productIds) {
        return productRepository.findAllById(productIds).stream()
                .collect(Collectors.toMap(Product::getId, Function.identity()));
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
