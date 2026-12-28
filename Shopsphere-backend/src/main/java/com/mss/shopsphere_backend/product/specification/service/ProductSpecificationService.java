//
//package com.mss.shopsphere_backend.product.specification.service;
//
//import java.util.Map;
//
//import org.springframework.http.HttpStatus;
//import org.springframework.stereotype.Service;
//
//import org.springframework.web.server.ResponseStatusException;
//
//import com.mss.shopsphere_backend.product.repository.ProductRepository;
//import com.mss.shopsphere_backend.product.specification.document.ProductSpecification;
//import com.mss.shopsphere_backend.product.specification.dto.ProductSpecificationRequest;
//import com.mss.shopsphere_backend.product.specification.repository.ProductSpecificationRepository;
//
//@Service
//public class ProductSpecificationService {
//
//    private final ProductRepository productRepository;
//    private final ProductSpecificationRepository specificationRepository;
//
//    public ProductSpecificationService(
//            ProductRepository productRepository,
//            ProductSpecificationRepository specificationRepository) {
//
//        this.productRepository = productRepository;
//        this.specificationRepository = specificationRepository;
//    }
//
//    public ProductSpecification save(
//            Long productId,
//            ProductSpecificationRequest request) {
//
//        if (!productRepository.existsById(productId)) {
//            throw new ResponseStatusException(
//                    HttpStatus.NOT_FOUND,
//                    "Product not found: " + productId
//            );
//        }
//
//        ProductSpecification document =
//                specificationRepository.findByProductId(productId)
//                .orElseGet(() -> new ProductSpecification(
//                        productId,
//                        request.specifications()
//                ));
//
//        document.setSpecifications(request.specifications());
//
//        return specificationRepository.save(document);
//    }
//
//    public ProductSpecification get(Long productId) {
//
//        return specificationRepository.findByProductId(productId)
//                .orElseThrow(() -> new ResponseStatusException(
//                        HttpStatus.NOT_FOUND,
//                        "Specifications not found for product: " + productId
//                ));
//    }
//
//    public void delete(Long productId) {
//
//        if (!productRepository.existsById(productId)) {
//            throw new ResponseStatusException(
//                    HttpStatus.NOT_FOUND,
//                    "Product not found: " + productId
//            );
//        }
//
//        specificationRepository.deleteByProductId(productId);
//    }
//}
