package com.shopcore.repository;

import com.shopcore.entity.Inventory;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface InventoryRepository extends JpaRepository<Inventory, Long> {

    @Query("select i from Inventory i where i.product.id = :productId")
    Optional<Inventory> findByProductId(@Param("productId") Long productId);

    /** Pessimistic write lock on a single inventory row (admin edits serialize with checkout). */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select i from Inventory i where i.product.id = :productId")
    Optional<Inventory> findForUpdateByProductId(@Param("productId") Long productId);

    /**
     * Pessimistic write locks, always in ascending product-id order to avoid deadlocks
     * between concurrent checkouts (TRD sections 5/6).
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select i from Inventory i where i.product.id in :ids order by i.product.id asc")
    List<Inventory> findAllByProductIdsForUpdate(@Param("ids") Collection<Long> ids);

    List<Inventory> findByQuantityLessThanEqualOrderByQuantityAsc(Integer threshold);
}
