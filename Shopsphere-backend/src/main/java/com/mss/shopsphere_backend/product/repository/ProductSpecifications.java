package com.mss.shopsphere_backend.product.repository;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.springframework.data.jpa.domain.Specification;

import com.mss.shopsphere_backend.product.entity.Product;
import com.mss.shopsphere_backend.product.entity.ProductStatus;

import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Predicate;

public final class ProductSpecifications {

    private ProductSpecifications() {
    }

    public static Specification<Product> filterProducts(
            String search,
            Long vendorId,
            Long categoryId,
            ProductStatus status) {
        return filterProducts(search, vendorId, categoryId, status, null, null);
    }

    public static Specification<Product> filterProducts(
            String search,
            Long vendorId,
            Long categoryId,
            ProductStatus status,
            BigDecimal minPrice,
            BigDecimal maxPrice) {

        return (root, query, cb) -> {

            List<Predicate> predicates = new ArrayList<>();

            if (search != null && !search.isBlank()) {

                String keyword = "%"
                        + search.trim().toLowerCase(Locale.ROOT)
                        + "%";

                Predicate nameMatch = cb.like(
                        cb.lower(root.get("name")), keyword);

                Predicate skuMatch = cb.like(
                        cb.lower(root.get("sku")), keyword);

                Predicate vendorMatch = cb.like(
                        cb.lower(root.join("vendor", JoinType.LEFT)
                                .get("businessName")), keyword);

                Predicate categoryMatch = cb.like(
                        cb.lower(root.join("category", JoinType.LEFT)
                                .get("name")), keyword);

                predicates.add(cb.or(
                        nameMatch,
                        skuMatch,
                        vendorMatch,
                        categoryMatch
                ));
            }

            if (vendorId != null) {
                predicates.add(cb.equal(
                        root.get("vendor").get("id"), vendorId));
            }

            if (categoryId != null) {
                predicates.add(cb.equal(
                        root.get("category").get("id"), categoryId));
            }

            if (status != null) {
                predicates.add(cb.equal(
                        root.get("status"), status));
            }

            if (minPrice != null) {
                predicates.add(cb.greaterThanOrEqualTo(
                        root.get("price"), minPrice));
            }

            if (maxPrice != null) {
                predicates.add(cb.lessThanOrEqualTo(
                        root.get("price"), maxPrice));
            }

            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }
}