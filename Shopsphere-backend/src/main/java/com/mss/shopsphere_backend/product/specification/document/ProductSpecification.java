//
//package com.mss.shopsphere_backend.product.specification.document;
//
//import java.time.LocalDateTime;
//import java.util.Map;
//
//import org.springframework.data.annotation.Id;
//import org.springframework.data.mongodb.core.index.Indexed;
//import org.springframework.data.mongodb.core.mapping.Document;
//
//@Document(collection = "product_specifications")
//public class ProductSpecification {
//
//    @Id
//    private String id;
//
//    @Indexed(unique = true)
//    private Long productId;
//
//    private Map<String, String> specifications;
//
//    private LocalDateTime createdAt;
//
//    private LocalDateTime updatedAt;
//
//    public ProductSpecification() {
//    }
//
//    public ProductSpecification(
//            Long productId,
//            Map<String, String> specifications) {
//
//        this.productId = productId;
//        this.specifications = specifications;
//
//        LocalDateTime now = LocalDateTime.now();
//        this.createdAt = now;
//        this.updatedAt = now;
//    }
//
//    public String getId() {
//        return id;
//    }
//
//    public Long getProductId() {
//        return productId;
//    }
//
//    public Map<String, String> getSpecifications() {
//        return specifications;
//    }
//
//    public LocalDateTime getCreatedAt() {
//        return createdAt;
//    }
//
//    public LocalDateTime getUpdatedAt() {
//        return updatedAt;
//    }
//
//    public void setSpecifications(Map<String, String> specifications) {
//        this.specifications = specifications;
//        this.updatedAt = LocalDateTime.now();
//    }
//}
