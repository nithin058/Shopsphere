
package com.mss.shopsphere_backend.category.service;

import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.cache.annotation.Caching;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mss.shopsphere_backend.category.dto.CategoryRequest;
import com.mss.shopsphere_backend.category.dto.CategoryResponse;
import com.mss.shopsphere_backend.category.entity.Category;
import com.mss.shopsphere_backend.category.repository.CategoryRepository;
import com.mss.shopsphere_backend.common.exception.CategoryAlreadyExistsException;
import com.mss.shopsphere_backend.common.exception.CategoryNotFoundException;
import com.mss.shopsphere_backend.config.CacheAndSchedulingConfig;

@Service
@Transactional
public class CategoryService {

    private static final Logger log = LoggerFactory.getLogger(CategoryService.class);

    private final CategoryRepository categoryRepository;

    public CategoryService(CategoryRepository categoryRepository) {
        this.categoryRepository = categoryRepository;
    }

    @Caching(evict = {
        @CacheEvict(value = CacheAndSchedulingConfig.CACHE_CATEGORIES, allEntries = true),
        @CacheEvict(value = CacheAndSchedulingConfig.CACHE_ADMIN_DASHBOARD, allEntries = true)
    })
    public CategoryResponse createCategory(CategoryRequest request) {

        String name = request.name().trim();

        if (categoryRepository.existsByNameIgnoreCase(name)) {
            throw new CategoryAlreadyExistsException(name);
        }

        Category category = new Category();
        category.setName(name);
        category.setDescription(request.description());
        category.setActive(request.active());

        Category saved = categoryRepository.save(category);
        log.info("Category created: id={}, name={}", saved.getId(), saved.getName());
        return mapToResponse(saved);
    }

    @Transactional(readOnly = true)
    @Cacheable(value = CacheAndSchedulingConfig.CACHE_CATEGORIES, key = "'all'")
    public List<CategoryResponse> getAllCategories() {

        return categoryRepository.findAllByOrderByNameAsc()
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public CategoryResponse getCategoryById(Long id) {

        Category category = findCategory(id);

        return mapToResponse(category);
    }

    @Caching(evict = {
        @CacheEvict(value = CacheAndSchedulingConfig.CACHE_CATEGORIES, allEntries = true),
        @CacheEvict(value = CacheAndSchedulingConfig.CACHE_ADMIN_DASHBOARD, allEntries = true)
    })
    public CategoryResponse updateCategory(
            Long id, CategoryRequest request) {

        Category category = findCategory(id);

        String name = request.name().trim();

        if (categoryRepository.existsByNameIgnoreCaseAndIdNot(name, id)) {
            throw new CategoryAlreadyExistsException(name);
        }

        category.setName(name);
        category.setDescription(request.description());
        category.setActive(request.active());

        Category saved = categoryRepository.save(category);
        log.info("Category created: id={}, name={}", saved.getId(), saved.getName());
        return mapToResponse(saved);
    }

    @Caching(evict = {
        @CacheEvict(value = CacheAndSchedulingConfig.CACHE_CATEGORIES, allEntries = true),
        @CacheEvict(value = CacheAndSchedulingConfig.CACHE_ADMIN_DASHBOARD, allEntries = true)
    })
    public void deleteCategory(Long id) {

        Category category = findCategory(id);

        categoryRepository.delete(category);
        log.info("Category deleted: id={}, name={}", id, category.getName());
    }

    private Category findCategory(Long id) {

        return categoryRepository.findById(id)
                .orElseThrow(() -> new CategoryNotFoundException(id));
    }

    private CategoryResponse mapToResponse(Category category) {

        return new CategoryResponse(
                category.getId(),
                category.getName(),
                category.getDescription(),
                category.isActive(),
                category.getCreatedAt()
        );
    }
}
