package com.mss.shopsphere_backend.outbox.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.mss.shopsphere_backend.outbox.entity.ProcessedEvent;

public interface ProcessedEventRepository extends JpaRepository<ProcessedEvent, Long> {
    boolean existsByEventIdAndConsumerName(String eventId, String consumerName);
}
