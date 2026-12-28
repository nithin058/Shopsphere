
package com.mss.shopsphere_backend.cart.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.mss.shopsphere_backend.cart.entity.Cart;

import jakarta.persistence.LockModeType;

public interface CartRepository extends JpaRepository<Cart, Long> {

    @EntityGraph(attributePaths = {
        "items",
        "items.product"
    })
    Optional<Cart> findByUser_Id(Long userId);
    
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        SELECT c
        FROM Cart c
        WHERE c.user.id = :userId
        """)
    Optional<Cart> findByUserIdForUpdate(
            @Param("userId") Long userId
    );

    boolean existsByUser_Id(Long userId);
}
