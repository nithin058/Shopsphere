
package com.mss.shopsphere_backend.product.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.mss.shopsphere_backend.product.dto.ProductThumbnailResponse;
import com.mss.shopsphere_backend.product.entity.ProductImage;

public interface ProductImageRepository
        extends JpaRepository<ProductImage, Long> {
	

@Query("""
    SELECT new com.mss.shopsphere_backend.product.dto.ProductThumbnailResponse(
        p.id,
        pi.imageUrl
    )
    FROM ProductImage pi
    JOIN pi.product p
    WHERE p.id IN :productIds
      AND pi.createdAt = (
          SELECT MIN(pi2.createdAt)
          FROM ProductImage pi2
          WHERE pi2.product.id = p.id
      )
      AND pi.id = (
          SELECT MIN(pi3.id)
          FROM ProductImage pi3
          WHERE pi3.product.id = p.id
            AND pi3.createdAt = pi.createdAt
      )
    ORDER BY p.id
    """)
List<ProductThumbnailResponse> findThumbnailsByProductIds(
        @Param("productIds") Collection<Long> productIds
);


    List<ProductImage> findAllByProduct_IdOrderByCreatedAtAsc(
            Long productId);

    Optional<ProductImage> findByIdAndProduct_Id(
            Long imageId, Long productId);

    boolean existsByCloudinaryPublicId(String publicId);

    long countByProduct_Id(Long productId);
}
