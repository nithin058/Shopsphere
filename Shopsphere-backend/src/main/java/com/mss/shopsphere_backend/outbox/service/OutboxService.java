package com.mss.shopsphere_backend.outbox.service;

import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.mss.shopsphere_backend.outbox.entity.OutboxEvent;
import com.mss.shopsphere_backend.outbox.entity.OutboxStatus;
import com.mss.shopsphere_backend.outbox.repository.OutboxEventRepository;

/**
 * Writes domain events into the MySQL {@code outbox_events} table
 * inside the caller's database transaction (Transactional Outbox Pattern).
 */
@Service
public class OutboxService {

    private final OutboxEventRepository outboxEventRepository;
    private final int maxRetries;

    public OutboxService(
            OutboxEventRepository outboxEventRepository,
            @Value("${shopsphere.outbox.max-retries:5}") int maxRetries) {
        this.outboxEventRepository = outboxEventRepository;
        this.maxRetries = maxRetries;
    }

    @Transactional(propagation = Propagation.REQUIRED)
    public OutboxEvent enqueue(
            String aggregateType,
            String aggregateId,
            String eventType,
            String jsonPayload) {

        OutboxEvent event = new OutboxEvent();
        event.setEventId(UUID.randomUUID().toString());
        event.setAggregateType(aggregateType);
        event.setAggregateId(aggregateId);
        event.setEventType(eventType);
        event.setPayload(jsonPayload);
        event.setStatus(OutboxStatus.PENDING);
        event.setMaxRetries(maxRetries);
        return outboxEventRepository.save(event);
    }
}
