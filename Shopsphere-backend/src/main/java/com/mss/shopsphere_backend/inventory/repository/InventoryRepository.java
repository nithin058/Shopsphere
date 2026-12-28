
package com.mss.shopsphere_backend.inventory.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;

import com.mss.shopsphere_backend.inventory.entity.Inventory;

public interface InventoryRepository
        extends JpaRepository<Inventory, Long> {

    Optional<Inventory> findByProduct_Id(Long productId);

    boolean existsByProduct_Id(Long productId);

    @Query("""
        SELECT i FROM Inventory i
        JOIN FETCH i.product p
        JOIN FETCH p.vendor v
        JOIN FETCH p.category c
        WHERE (:vendorId IS NULL OR v.id = :vendorId)
        ORDER BY i.availableQuantity ASC, p.name ASC
    """)
    List<Inventory> findAllWithProductDetails(@Param("vendorId") Long vendorId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        SELECT i FROM Inventory i
        WHERE i.product.id = :productId
    """)
    Optional<Inventory> findByProductIdForUpdate(
        @Param("productId") Long productId
    );
}
