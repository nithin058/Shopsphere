
package com.mss.shopsphere_backend.cart.service;

import java.math.BigDecimal;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.mss.shopsphere_backend.cart.dto.AddToCartRequest;
import com.mss.shopsphere_backend.cart.dto.CartItemResponse;
import com.mss.shopsphere_backend.cart.dto.CartResponse;
import com.mss.shopsphere_backend.cart.dto.UpdateCartItemRequest;
import com.mss.shopsphere_backend.cart.entity.Cart;
import com.mss.shopsphere_backend.cart.entity.CartItem;
import com.mss.shopsphere_backend.cart.repository.CartItemRepository;
import com.mss.shopsphere_backend.cart.repository.CartRepository;
import com.mss.shopsphere_backend.inventory.entity.Inventory;
import com.mss.shopsphere_backend.inventory.repository.InventoryRepository;
import com.mss.shopsphere_backend.product.entity.Product;
import com.mss.shopsphere_backend.product.entity.ProductStatus;
import com.mss.shopsphere_backend.product.repository.ProductRepository;
import com.mss.shopsphere_backend.user.entity.User;
import com.mss.shopsphere_backend.user.repository.UserRepository;

@Service
@Transactional
public class CartService {

    private final CartRepository cartRepository;
    private final CartItemRepository cartItemRepository;
    private final UserRepository userRepository;
    private final ProductRepository productRepository;
    private final InventoryRepository inventoryRepository;

    public CartService(
            CartRepository cartRepository,
            CartItemRepository cartItemRepository,
            UserRepository userRepository,
            ProductRepository productRepository,
            InventoryRepository inventoryRepository) {

        this.cartRepository = cartRepository;
        this.cartItemRepository = cartItemRepository;
        this.userRepository = userRepository;
        this.productRepository = productRepository;
        this.inventoryRepository = inventoryRepository;
    }

    // GET CART (avoids redundant second query; getOrCreateCart already uses @EntityGraph)
    @Transactional
    public CartResponse getCart(Long userId) {

        Cart cart = getOrCreateCart(userId);

        return toResponse(cart);
    }

    // ADD PRODUCT TO CART
    public CartResponse addToCart(
            Long userId,
            AddToCartRequest request) {

        Cart cart = getOrCreateCart(userId);

        Product product = productRepository.findById(request.productId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Product not found: " + request.productId()
                ));

        validateProduct(product);

        Inventory inventory = getInventory(product.getId());

        CartItem existingItem = cartItemRepository
                .findByCart_IdAndProduct_Id(cart.getId(), product.getId())
                .orElse(null);

        int finalQuantity;

        if (existingItem != null) {

            try {
                finalQuantity = Math.addExact(
                        existingItem.getQuantity(),
                        request.quantity()
                );
            } catch (ArithmeticException ex) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Requested quantity is too large"
                );
            }

            validateStock(inventory, finalQuantity);

            existingItem.setQuantity(finalQuantity);

            cartItemRepository.save(existingItem);

        } else {

            finalQuantity = request.quantity();

            validateStock(inventory, finalQuantity);

            CartItem item = new CartItem();
            item.setProduct(product);
            item.setQuantity(finalQuantity);

            cart.addItem(item);

            cartRepository.save(cart);
        }

        return toResponse(cartRepository.findByUser_Id(userId)
                .orElseThrow());
    }

    // UPDATE CART ITEM QUANTITY
    public CartResponse updateCartItem(
            Long userId,
            Long itemId,
            UpdateCartItemRequest request) {

        Cart cart = getOrCreateCart(userId);

        CartItem item = cartItemRepository
                .findByIdAndCart_Id(itemId, cart.getId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Cart item not found: " + itemId
                ));

        Inventory inventory = getInventory(item.getProduct().getId());

        validateStock(inventory, request.quantity());

        item.setQuantity(request.quantity());

        cartItemRepository.save(item);

        return toResponse(cartRepository.findByUser_Id(userId)
                .orElseThrow());
    }

    // REMOVE SINGLE ITEM
    public CartResponse removeCartItem(
            Long userId,
            Long itemId) {

        Cart cart = getOrCreateCart(userId);

        CartItem item = cartItemRepository
                .findByIdAndCart_Id(itemId, cart.getId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Cart item not found: " + itemId
                ));

        cart.removeItem(item);

        cartRepository.save(cart);

        return toResponse(cartRepository.findByUser_Id(userId)
                .orElseThrow());
    }

    // CLEAR CART
    public void clearCart(Long userId) {

        Cart cart = getOrCreateCart(userId);

        while (!cart.getItems().isEmpty()) {
            cart.removeItem(cart.getItems().get(0));
        }

        cartRepository.save(cart);
    }

    // FIND OR CREATE CART
    private Cart getOrCreateCart(Long userId) {

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "User not found: " + userId
                ));

        if (!Boolean.TRUE.equals(user.getActive())) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Inactive users cannot manage carts"
            );
        }

        return cartRepository.findByUser_Id(userId)
                .orElseGet(() -> {
                    Cart newCart = new Cart();
                    newCart.setUser(user);
                    return cartRepository.save(newCart);
                });
    }

    // VALIDATE PRODUCT
    private void validateProduct(Product product) {

        if (product.getStatus() != ProductStatus.ACTIVE) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "This product is not available for purchase"
            );
        }
    }

    // GET INVENTORY
    private Inventory getInventory(Long productId) {

        return inventoryRepository.findByProduct_Id(productId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "Inventory is not initialized for product: "
                                + productId
                ));
    }

    // VALIDATE AVAILABLE STOCK
    private void validateStock(
            Inventory inventory,
            int requestedQuantity) {

        if (requestedQuantity > inventory.getAvailableQuantity()) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Insufficient stock. Available quantity: "
                            + inventory.getAvailableQuantity()
            );
        }
    }

    // ENTITY TO RESPONSE
    private CartResponse toResponse(Cart cart) {

        List<CartItemResponse> items = cart.getItems()
                .stream()
                .map(item -> {

                    BigDecimal unitPrice = item.getProduct().getPrice();

                    BigDecimal lineTotal = unitPrice.multiply(
                            BigDecimal.valueOf(item.getQuantity())
                    );

                    return new CartItemResponse(
                            item.getId(),
                            item.getProduct().getId(),
                            item.getProduct().getName(),
                            item.getProduct().getSku(),
                            unitPrice,
                            item.getQuantity(),
                            lineTotal
                    );
                })
                .toList();

        int totalItems = items.stream()
                .mapToInt(CartItemResponse::quantity)
                .sum();

        BigDecimal subtotal = items.stream()
                .map(CartItemResponse::lineTotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        return new CartResponse(
                cart.getId(),
                cart.getUser().getId(),
                items,
                totalItems,
                subtotal,
                cart.getCreatedAt()
        );
    }
}
