package com.mss.shopsphere_backend.auth.security;

import java.util.Locale;

import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mss.shopsphere_backend.user.entity.User;
import com.mss.shopsphere_backend.user.entity.UserRole;
import com.mss.shopsphere_backend.user.repository.UserRepository;
import com.mss.shopsphere_backend.vendor.repository.VendorRepository;

/**
 * Loads {@link CustomUserDetails} from MySQL by normalized email address.
 * For VENDOR users, resolves the linked vendor ID from the database.
 */
@Service
public class CustomUserDetailsService implements UserDetailsService {

    private final UserRepository userRepository;
    private final VendorRepository vendorRepository;

    public CustomUserDetailsService(
            UserRepository userRepository,
            VendorRepository vendorRepository) {
        this.userRepository = userRepository;
        this.vendorRepository = vendorRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public UserDetails loadUserByUsername(String rawEmail) throws UsernameNotFoundException {
        if (rawEmail == null || rawEmail.isBlank()) {
            throw new UsernameNotFoundException("User not found");
        }

        String email = rawEmail.trim().toLowerCase(Locale.ROOT);
        User user = userRepository.findByEmailIgnoreCase(email)
            .orElseThrow(() -> new UsernameNotFoundException("User not found"));

        Long vendorId = user.getRole() == UserRole.VENDOR
            ? vendorRepository.findByUser_Id(user.getId()).map(v -> v.getId()).orElse(null)
            : null;

        return new CustomUserDetails(user, vendorId);
    }
}
