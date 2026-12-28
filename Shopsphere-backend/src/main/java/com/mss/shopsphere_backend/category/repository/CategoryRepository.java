
package com.mss.shopsphere_backend.category.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.mss.shopsphere_backend.category.entity.Category;

public interface CategoryRepository
        extends JpaRepository<Category, Long> {

    List<Category> findAllByOrderByNameAsc();

    boolean existsByNameIgnoreCase(String name);

    boolean existsByNameIgnoreCaseAndIdNot(
        String name, Long id
    );
}
