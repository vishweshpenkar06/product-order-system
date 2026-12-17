package com.shopcore.repository;

import com.shopcore.entity.Product;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ProductRepository extends JpaRepository<Product, Long> {

    boolean existsBySkuIgnoreCase(String sku);

    long countByCategoryId(Long categoryId);

    @EntityGraph(attributePaths = {"category", "inventory"})
    @Query("select p from Product p where (:enabled is null or p.enabled = :enabled)"
            + " and (:categoryId is null or p.category.id = :categoryId)"
            + " and (:q is null or lower(p.name) like lower(concat('%', :q, '%')))")
    Page<Product> search(@Param("enabled") Boolean enabled,
                         @Param("categoryId") Long categoryId,
                         @Param("q") String q,
                         Pageable pageable);
}
