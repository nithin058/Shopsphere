
package com.mss.shopsphere_backend.user.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.mss.shopsphere_backend.user.entity.User;

public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByEmailIgnoreCase(String email);

    Optional<User> findByOauthSubject(String oauthSubject);

    boolean existsByEmailIgnoreCase(String email);
}
