package com.shopcore.repository;

import com.shopcore.entity.Order;
import com.shopcore.enums.OrderStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Optional;

public interface OrderRepository extends JpaRepository<Order, Long> {

    Page<Order> findByUser_IdOrderByPlacedAtDesc(Long userId, Pageable pageable);

    @EntityGraph(attributePaths = {"items", "items.product", "user"})
    Optional<Order> findByIdAndUser_Id(Long id, Long userId);

    @EntityGraph(attributePaths = {"items", "items.product", "user"})
    @Query("select o from Order o where o.id = :id")
    Optional<Order> findByIdWithItems(@Param("id") Long id);

    boolean existsByOrderNumber(String orderNumber);

    @Query("select o from Order o where (:userId is null or o.user.id = :userId)"
            + " and (:status is null or o.status = :status)"
            + " and (:from is null or o.placedAt >= :from)"
            + " and (:to is null or o.placedAt <= :to)"
            + " order by o.placedAt desc")
    Page<Order> searchAll(@Param("userId") Long userId,
                          @Param("status") OrderStatus status,
                          @Param("from") Instant from,
                          @Param("to") Instant to,
                          Pageable pageable);
}
