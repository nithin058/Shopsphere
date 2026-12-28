package com.mss.shopsphere_backend.auth.repository;

import java.time.Instant;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.mss.shopsphere_backend.auth.entity.PasswordResetOtp;

import jakarta.persistence.LockModeType;

public interface PasswordResetOtpRepository extends JpaRepository<PasswordResetOtp, Long> {

    @Query("SELECT COUNT(o) FROM PasswordResetOtp o WHERE o.user.id = :userId AND o.createdAt >= :since")
    long countRecentRequests(@Param("userId") Long userId, @Param("since") Instant since);

    @Query("SELECT MAX(o.createdAt) FROM PasswordResetOtp o WHERE o.user.id = :userId")
    Optional<Instant> findLatestCreatedAt(@Param("userId") Long userId);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("UPDATE PasswordResetOtp o SET o.consumedAt = :now "
        + "WHERE o.user.id = :userId AND o.consumedAt IS NULL")
    int invalidateOpenOtpsForUser(@Param("userId") Long userId, @Param("now") Instant now);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT o FROM PasswordResetOtp o JOIN FETCH o.user u "
        + "WHERE LOWER(u.email) = LOWER(:email) AND o.consumedAt IS NULL AND o.verifiedAt IS NULL "
        + "ORDER BY o.id DESC LIMIT 1")
    Optional<PasswordResetOtp> findLatestActiveOtpForUpdate(@Param("email") String email);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT o FROM PasswordResetOtp o JOIN FETCH o.user u "
        + "WHERE o.resetTokenHash = :hash")
    Optional<PasswordResetOtp> findByResetTokenHashForUpdate(@Param("hash") String hash);
}
