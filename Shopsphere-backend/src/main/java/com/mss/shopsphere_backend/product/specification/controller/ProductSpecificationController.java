//
//package com.mss.shopsphere_backend.product.specification.controller;
//
//import java.util.Map;
//
//import org.springframework.http.ResponseEntity;
//import org.springframework.web.bind.annotation.*;
//
//import com.mss.shopsphere_backend.product.specification.document.ProductSpecification;
//import com.mss.shopsphere_backend.product.specification.dto.ProductSpecificationRequest;
//import com.mss.shopsphere_backend.product.specification.service.ProductSpecificationService;
//
//import jakarta.validation.Valid;
//
//@RestController
//@RequestMapping("/api/v1/products/{productId}/specifications")
//public class ProductSpecificationController {
//
//    private final ProductSpecificationService specificationService;
//
//    public ProductSpecificationController(
//            ProductSpecificationService specificationService) {
//        this.specificationService = specificationService;
//    }
//
//    @PutMapping
//    public ResponseEntity<Map<String, Object>> save(
//            @PathVariable Long productId,
//            @Valid @RequestBody ProductSpecificationRequest request) {
//
//        ProductSpecification saved =
//                specificationService.save(productId, request);
//
//        return ResponseEntity.ok(Map.of(
//                "id", saved.getId(),
//                "productId", saved.getProductId(),
//                "specifications", saved.getSpecifications(),
//                "createdAt", saved.getCreatedAt(),
//                "updatedAt", saved.getUpdatedAt()
//        ));
//    }
//
//    @GetMapping
//    public ResponseEntity<Map<String, Object>> get(
//            @PathVariable Long productId) {
//
//        ProductSpecification document =
//                specificationService.get(productId);
//
//        return ResponseEntity.ok(Map.of(
//                "id", document.getId(),
//                "productId", document.getProductId(),
//                "specifications", document.getSpecifications(),
//                "createdAt", document.getCreatedAt(),
//                "updatedAt", document.getUpdatedAt()
//        ));
//    }
//
//    @DeleteMapping
//    public ResponseEntity<Void> delete(
//            @PathVariable Long productId) {
//
//        specificationService.delete(productId);
//
//        return ResponseEntity.noContent().build();
//    }
//}
