//
//package com.mss.shopsphere_backend.product.specification.repository;
//
//import java.util.Optional;
//
//import org.springframework.data.mongodb.repository.MongoRepository;
//
//import com.mss.shopsphere_backend.product.specification.document.ProductSpecification;
//
//public interface ProductSpecificationRepository
//        extends MongoRepository<ProductSpecification, String> {
//
//    Optional<ProductSpecification> findByProductId(Long productId);
//
//    boolean existsByProductId(Long productId);
//
//    void deleteByProductId(Long productId);
//}
