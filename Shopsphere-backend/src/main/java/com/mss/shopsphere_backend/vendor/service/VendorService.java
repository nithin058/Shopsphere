
package com.mss.shopsphere_backend.vendor.service;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mss.shopsphere_backend.auth.security.AuthenticatedUserProvider;
import com.mss.shopsphere_backend.vendor.dto.VendorRequest;
import com.mss.shopsphere_backend.vendor.dto.VendorResponse;
import com.mss.shopsphere_backend.vendor.entity.Vendor;
import com.mss.shopsphere_backend.vendor.entity.VendorStatus;
import com.mss.shopsphere_backend.vendor.repository.VendorRepository;

@Service
@Transactional
public class VendorService {

    private final VendorRepository repository;
    private final AuthenticatedUserProvider authUser;

    public VendorService(VendorRepository repository, AuthenticatedUserProvider authUser) {
        this.repository = repository;
        this.authUser = authUser;
    }

    public VendorResponse create(VendorRequest request) {

        String email = request.email().trim().toLowerCase();

        if (repository.existsByEmailIgnoreCase(email)) {
            throw new VendorAlreadyExistsException(email);
        }

        Vendor vendor = new Vendor();
        vendor.setBusinessName(request.businessName().trim());
        vendor.setEmail(email);
        vendor.setPhone(request.phone().trim());
        vendor.setDescription(request.description());

        return toResponse(repository.save(vendor));
    }

    @Transactional(readOnly = true)
    public List<VendorResponse> getAll() {
        return repository.findAll()
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public VendorResponse getById(Long id) {
        return toResponse(findVendor(id));
    }

    public VendorResponse update(Long id, VendorRequest request) {

        authUser.assertOwnsVendorOrAdmin(id);

        Vendor vendor = findVendor(id);

        String email = request.email().trim().toLowerCase();

        if (repository.existsByEmailIgnoreCaseAndIdNot(email, id)) {
            throw new VendorAlreadyExistsException(email);
        }

        vendor.setBusinessName(request.businessName().trim());
        vendor.setEmail(email);
        vendor.setPhone(request.phone().trim());
        vendor.setDescription(request.description());

        return toResponse(repository.save(vendor));
    }

    public VendorResponse updateStatus(
            Long id,
            VendorStatus status) {

        Vendor vendor = findVendor(id);
        vendor.setStatus(status);

        return toResponse(repository.save(vendor));
    }

    public void delete(Long id) {
        Vendor vendor = findVendor(id);
        repository.delete(vendor);
    }

    private Vendor findVendor(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new VendorNotFoundException(id));
    }

    private VendorResponse toResponse(Vendor vendor) {
        return new VendorResponse(
                vendor.getId(),
                vendor.getBusinessName(),
                vendor.getEmail(),
                vendor.getPhone(),
                vendor.getDescription(),
                vendor.getStatus(),
                vendor.getCreatedAt()
        );
    }
}
