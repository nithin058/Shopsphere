package com.mss.shopsphere_backend.vendor.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.mss.shopsphere_backend.vendor.entity.Vendor;

public interface VendorRepository extends JpaRepository<Vendor, Long> {

    boolean existsByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCaseAndIdNot(String email, Long id);

    Optional<Vendor> findByUser_Id(Long userId);

    boolean existsByUser_Id(Long userId);
}
