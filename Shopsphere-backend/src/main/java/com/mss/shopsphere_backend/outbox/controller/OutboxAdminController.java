package com.mss.shopsphere_backend.outbox.controller;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import com.mss.shopsphere_backend.outbox.entity.OutboxEvent;
import com.mss.shopsphere_backend.outbox.entity.OutboxStatus;
import com.mss.shopsphere_backend.outbox.repository.OutboxEventRepository;

/**
 * Admin observability endpoints for inspecting and replaying Transactional Outbox events.
 */
@RestController
@RequestMapping("/api/v1/admin/outbox")
@PreAuthorize("hasRole('ADMIN')")
public class OutboxAdminController {

    private final OutboxEventRepository outboxEventRepository;

    public OutboxAdminController(OutboxEventRepository outboxEventRepository) {
        this.outboxEventRepository = outboxEventRepository;
    }

    @GetMapping
    public ResponseEntity<List<OutboxEvent>> listEvents(
            @RequestParam(required = false) OutboxStatus status) {
        List<OutboxEvent> events = status == null
            ? outboxEventRepository.findTop50ByOrderByIdDesc()
            : outboxEventRepository.findTop50ByStatusOrderByIdDesc(status);
        return ResponseEntity.ok(events);
    }

    @PostMapping("/{id}/retry")
    public ResponseEntity<OutboxEvent> retryEvent(@PathVariable Long id) {
        OutboxEvent event = outboxEventRepository.findById(id)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Outbox event not found"));

        event.setStatus(OutboxStatus.PENDING);
        event.setRetryCount(0);
        event.setNextRetryAt(LocalDateTime.now());
        event.setLastError(null);
        return ResponseEntity.ok(outboxEventRepository.save(event));
    }
}
