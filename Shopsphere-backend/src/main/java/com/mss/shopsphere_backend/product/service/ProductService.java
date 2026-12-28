
package com.mss.shopsphere_backend.product.service;

import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.mss.shopsphere_backend.auth.security.AuthenticatedUserProvider;
import com.mss.shopsphere_backend.category.entity.Category;
import com.mss.shopsphere_backend.category.repository.CategoryRepository;
import com.mss.shopsphere_backend.config.CacheAndSchedulingConfig;
import com.mss.shopsphere_backend.inventory.entity.Inventory;
import com.mss.shopsphere_backend.inventory.repository.InventoryRepository;
import com.mss.shopsphere_backend.product.dto.ProductRequest;
import com.mss.shopsphere_backend.product.dto.ProductResponse;
import com.mss.shopsphere_backend.product.dto.ProductStatusRequest;
import com.mss.shopsphere_backend.product.entity.Product;
import com.mss.shopsphere_backend.product.entity.ProductStatus;
import com.mss.shopsphere_backend.product.repository.ProductRepository;
import com.mss.shopsphere_backend.product.repository.ProductSpecifications;
import com.mss.shopsphere_backend.vendor.entity.Vendor;
import com.mss.shopsphere_backend.vendor.repository.VendorRepository;

@Service
@Transactional
public class ProductService {

    private static final Logger log = LoggerFactory.getLogger(ProductService.class);

    private final ProductRepository productRepository;
    private final VendorRepository vendorRepository;
    private final CategoryRepository categoryRepository;
    private final InventoryRepository inventoryRepository;
    private final AuthenticatedUserProvider authUser;

    public ProductService(
            ProductRepository productRepository,
            VendorRepository vendorRepository,
            CategoryRepository categoryRepository,
            InventoryRepository inventoryRepository,
            AuthenticatedUserProvider authUser) {

        this.productRepository = productRepository;
        this.vendorRepository = vendorRepository;
        this.categoryRepository = categoryRepository;
        this.inventoryRepository = inventoryRepository;
        this.authUser = authUser;
    }

    // CREATE
@Transactional
@CacheEvict(value = CacheAndSchedulingConfig.CACHE_ADMIN_DASHBOARD, allEntries = true)
public ProductResponse create(ProductRequest request) {

    // Ownership check: VENDOR callers can only create products under their own vendorId (derived from SecurityContext)
    authUser.assertOwnsVendorOrAdmin(request.vendorId());

    String sku = normalizeSku(request.sku());

    if (productRepository.existsBySkuIgnoreCase(sku)) {
        throw new ProductAlreadyExistsException(sku);
    }

    Vendor vendor = getVendor(request.vendorId());
    Category category = getCategory(request.categoryId());

    Product product = new Product();

    product.setVendor(vendor);
    product.setCategory(category);
    product.setName(request.name().trim());
    product.setSku(sku);
    product.setDescription(request.description());
    product.setPrice(request.price());
    product.setStatus(ProductStatus.DRAFT);

    // 1. Save product
    Product savedProduct = productRepository.save(product);

    // 2. Automatically create inventory
    Inventory inventory = new Inventory();

    inventory.setProduct(savedProduct);
    inventory.setAvailableQuantity(0);
    inventory.setLowStockThreshold(5);

    inventoryRepository.save(inventory);
    log.info("Product created: id={}, sku={}, vendorId={}, categoryId={}",
        savedProduct.getId(), savedProduct.getSku(), vendor.getId(), category.getId());

    // 3. Return product response
    return toResponse(savedProduct);
}


    // GET ALL
    @Transactional(readOnly = true)
    public List<ProductResponse> getAll() {

        return productRepository.findAllByOrderByCreatedAtDesc()
                .stream()
                .map(this::toResponse)
                .toList();
    }

    // GET BY ID
    @Transactional(readOnly = true)
    public ProductResponse getById(Long id) {

        return productRepository.findWithDetailsById(id)
                .map(this::toResponse)
                .orElseThrow(() -> new ProductNotFoundException(id));
    }

    // UPDATE
    @CacheEvict(value = CacheAndSchedulingConfig.CACHE_ADMIN_DASHBOARD, allEntries = true)
    public ProductResponse update(Long id, ProductRequest request) {

        Product product = getProduct(id);

        // Verify caller owns the existing product AND cannot reassign it to another vendor
        authUser.assertOwnsVendorOrAdmin(product.getVendor().getId());
        authUser.assertOwnsVendorOrAdmin(request.vendorId());

        String sku = normalizeSku(request.sku());

        if (productRepository.existsBySkuIgnoreCaseAndIdNot(sku, id)) {
            throw new ProductAlreadyExistsException(sku);
        }

        Vendor vendor = getVendor(request.vendorId());
        Category category = getCategory(request.categoryId());

        product.setVendor(vendor);
        product.setCategory(category);
        product.setName(request.name().trim());
        product.setSku(sku);
        product.setDescription(request.description());
        product.setPrice(request.price());

        return toResponse(productRepository.save(product));
    }

    // UPDATE STATUS
    @CacheEvict(value = CacheAndSchedulingConfig.CACHE_ADMIN_DASHBOARD, allEntries = true)
    public ProductResponse updateStatus(
            Long id,
            ProductStatusRequest request) {

        Product product = getProduct(id);
        authUser.assertOwnsVendorOrAdmin(product.getVendor().getId());

        product.setStatus(request.status());

        return toResponse(productRepository.save(product));
    }

    // DELETE
    @CacheEvict(value = CacheAndSchedulingConfig.CACHE_ADMIN_DASHBOARD, allEntries = true)
    public void delete(Long id) {

        Product product = getProduct(id);
        authUser.assertOwnsVendorOrAdmin(product.getVendor().getId());

        productRepository.delete(product);
        log.info("Product deleted: id={}, sku={}", id, product.getSku());
    }

    // FIND PRODUCT
    private Product getProduct(Long id) {

        return productRepository.findById(id)
                .orElseThrow(() -> new ProductNotFoundException(id));
    }

    // FIND VENDOR
    private Vendor getVendor(Long id) {

        return vendorRepository.findById(id)
                .orElseThrow(() -> new ProductVendorNotFoundException(id));
    }

    // FIND CATEGORY
    private Category getCategory(Long id) {

        return categoryRepository.findById(id)
                .orElseThrow(() -> new ProductCategoryNotFoundException(id));
    }

    // NORMALIZE SKU
    private String normalizeSku(String sku) {

        return sku.trim().toUpperCase(Locale.ROOT);
    }

    // ENTITY TO RESPONSE DTO
    private ProductResponse toResponse(Product product) {

        return new ProductResponse(
                product.getId(),
                product.getVendor().getId(),
                product.getVendor().getBusinessName(),
                product.getCategory().getId(),
                product.getCategory().getName(),
                product.getName(),
                product.getSku(),
                product.getDescription(),
                product.getPrice(),
                product.getStatus(),
                product.getCreatedAt(),
                product.getUpdatedAt()
        );
    }

    // SEARCH, FILTER, SORT AND PAGINATION
    @Transactional(readOnly = true)
    public Page<ProductResponse> searchProducts(
            int page,
            int size,
            String sortBy,
            String direction,
            String search,
            Long vendorId,
            Long categoryId,
            ProductStatus status) {
        return searchProducts(page, size, sortBy, direction, search, vendorId, categoryId, status, null, null);
    }

    @Transactional(readOnly = true)
    public Page<ProductResponse> searchProducts(
            int page,
            int size,
            String sortBy,
            String direction,
            String search,
            Long vendorId,
            Long categoryId,
            ProductStatus status,
            BigDecimal minPrice,
            BigDecimal maxPrice) {

        // Validate page number
        if (page < 0) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Page cannot be negative");
        }

        // Validate page size
        if (size < 1 || size > 100) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Page size must be between 1 and 100");
        }

        // Allowed sorting fields
        List<String> allowedSortFields = List.of(
                "name",
                "price",
                "createdAt",
                "sku",
                "status"
        );

        if (!allowedSortFields.contains(sortBy)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid sort field: " + sortBy);
        }

        // Validate sort direction
        Sort.Direction sortDirection;

        try {
            sortDirection = Sort.Direction.fromString(direction);

        } catch (IllegalArgumentException ex) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Direction must be asc or desc");
        }

        // Apply sorting with ID as tie-breaker
        Sort sort = Sort.by(sortDirection, sortBy)
                .and(Sort.by(Sort.Direction.ASC, "id"));

        // Create pagination request
        Pageable pageable = PageRequest.of(page, size, sort);

        // Build dynamic search filters
        Specification<Product> specification =
                ProductSpecifications.filterProducts(
                        search,
                        vendorId,
                        categoryId,
                        status,
                        minPrice,
                        maxPrice
                );

        // Execute filtered and paginated query
        Page<Product> products =
                productRepository.findAll(specification, pageable);

        // Convert entities into response DTOs
        return products.map(this::toResponse);
    }
}
