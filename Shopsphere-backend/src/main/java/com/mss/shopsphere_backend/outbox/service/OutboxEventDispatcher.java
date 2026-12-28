package com.mss.shopsphere_backend.outbox.service;

import com.mss.shopsphere_backend.outbox.entity.OutboxEvent;

/**
 * Pluggable event dispatcher invoked by {@link OutboxPublisher}.
 * Currently dispatches to in-process notification/email handlers;
 * when Apache Kafka is justified later, register a Kafka producer implementation
 * without modifying CheckoutService or OrderService.
 */
public interface OutboxEventDispatcher {
    String consumerName();
    void dispatch(OutboxEvent event) throws Exception;
}
