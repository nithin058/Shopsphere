package com.mss.shopsphere_backend.outbox.repository;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.mss.shopsphere_backend.outbox.entity.OutboxEvent;
import com.mss.shopsphere_backend.outbox.entity.OutboxStatus;

public interface OutboxEventRepository extends JpaRepository<OutboxEvent, Long> {

    /**
     * Uses MySQL 8 FOR UPDATE SKIP LOCKED so multiple publisher instances
     * can safely claim distinct pending events without duplicate dispatch.
     */
    @Query(
        value = """
            SELECT * FROM outbox_events
            WHERE status = 'PENDING'
              AND next_retry_at <= :now
            ORDER BY id ASC
            LIMIT :limit
            FOR UPDATE SKIP LOCKED
            """,
        nativeQuery = true
    )
    List<OutboxEvent> findBatchForDispatch(
        @Param("now") LocalDateTime now,
        @Param("limit") int limit
    );

    List<OutboxEvent> findTop50ByOrderByIdDesc();

    List<OutboxEvent> findTop50ByStatusOrderByIdDesc(OutboxStatus status);
}
