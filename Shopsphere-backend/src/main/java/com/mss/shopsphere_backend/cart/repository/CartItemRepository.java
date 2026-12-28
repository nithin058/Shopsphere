
package com.mss.shopsphere_backend.cart.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.mss.shopsphere_backend.cart.entity.CartItem;

public interface CartItemRepository
        extends JpaRepository<CartItem, Long> {

    Optional<CartItem> findByCart_IdAndProduct_Id(
        Long cartId,
        Long productId
    );

    Optional<CartItem> findByIdAndCart_Id(
        Long itemId,
        Long cartId
    );

    void deleteByCart_Id(Long cartId);
}
