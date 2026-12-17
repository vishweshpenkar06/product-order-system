package com.shopcore.repository;

import com.shopcore.entity.Cart;
import com.shopcore.enums.CartStatus;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface CartRepository extends JpaRepository<Cart, Long> {

    @EntityGraph(attributePaths = {"items", "items.product", "items.product.category", "items.product.inventory"})
    Optional<Cart> findByUser_IdAndStatus(Long userId, CartStatus status);
}
