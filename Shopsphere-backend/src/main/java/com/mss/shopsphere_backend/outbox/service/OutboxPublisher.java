package com.mss.shopsphere_backend.outbox.service;

import java.time.LocalDateTime;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.mss.shopsphere_backend.outbox.entity.OutboxEvent;
import com.mss.shopsphere_backend.outbox.entity.OutboxStatus;
import com.mss.shopsphere_backend.outbox.entity.ProcessedEvent;
import com.mss.shopsphere_backend.outbox.repository.OutboxEventRepository;
import com.mss.shopsphere_backend.outbox.repository.ProcessedEventRepository;

/**
 * Reliable at-least-once background publisher for the Transactional Outbox Pattern.
 * Claims rows using MySQL 8 FOR UPDATE SKIP LOCKED, enforces idempotency per consumer
 * via {@code processed_events}, retries with exponential backoff, and moves exhausted
 * events to FAILED (dead-letter state) for manual inspection/replay.
 */
@Component
@ConditionalOnProperty(name = "shopsphere.outbox.enabled", havingValue = "true", matchIfMissing = true)
public class OutboxPublisher {

    private static final Logger log = LoggerFactory.getLogger(OutboxPublisher.class);

    private final OutboxEventRepository outboxEventRepository;
    private final ProcessedEventRepository processedEventRepository;
    private final List<OutboxEventDispatcher> dispatchers;
    private final int batchSize;

    public OutboxPublisher(
            OutboxEventRepository outboxEventRepository,
            ProcessedEventRepository processedEventRepository,
            List<OutboxEventDispatcher> dispatchers,
            @Value("${shopsphere.outbox.batch-size:20}") int batchSize) {
        this.outboxEventRepository = outboxEventRepository;
        this.processedEventRepository = processedEventRepository;
        this.dispatchers = dispatchers;
        this.batchSize = batchSize;
    }

    @Scheduled(fixedDelayString = "${shopsphere.outbox.poll-interval-ms:5000}")
    @Transactional
    public void publishPendingEvents() {
        List<OutboxEvent> batch = outboxEventRepository.findBatchForDispatch(
            LocalDateTime.now(), batchSize);

        for (OutboxEvent event : batch) {
            processSingleEvent(event);
        }
    }

    private void processSingleEvent(OutboxEvent event) {
        try {
            event.setStatus(OutboxStatus.PROCESSING);
            for (OutboxEventDispatcher dispatcher : dispatchers) {
                if (processedEventRepository.existsByEventIdAndConsumerName(
                        event.getEventId(), dispatcher.consumerName())) {
                    continue; // Idempotent skip
                }
                dispatcher.dispatch(event);
                processedEventRepository.save(
                    new ProcessedEvent(event.getEventId(), dispatcher.consumerName()));
            }
            event.setStatus(OutboxStatus.PUBLISHED);
            event.setPublishedAt(LocalDateTime.now());
            event.setLastError(null);
            outboxEventRepository.save(event);
            log.info("Outbox event published: type={}, eventId={}", event.getEventType(), event.getEventId());
        } catch (Exception ex) {
            int nextRetry = event.getRetryCount() + 1;
            event.setRetryCount(nextRetry);
            String msg = ex.getMessage() == null ? ex.getClass().getSimpleName() : ex.getMessage();
            event.setLastError(msg.length() > 990 ? msg.substring(0, 990) : msg);

            if (nextRetry >= event.getMaxRetries()) {
                event.setStatus(OutboxStatus.FAILED);
                log.error("Outbox event dead-lettered after {} attempts: eventId={}, error={}",
                    nextRetry, event.getEventId(), msg);
            } else {
                long backoffSeconds = Math.min(300, (long) Math.pow(2, nextRetry) * 5L);
                event.setStatus(OutboxStatus.PENDING);
                event.setNextRetryAt(LocalDateTime.now().plusSeconds(backoffSeconds));
                log.warn("Outbox event retry {} scheduled in {}s: eventId={}, error={}",
                    nextRetry, backoffSeconds, event.getEventId(), msg);
            }
            outboxEventRepository.save(event);
        }
    }
}
