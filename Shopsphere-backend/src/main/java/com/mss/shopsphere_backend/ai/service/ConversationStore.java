package com.mss.shopsphere_backend.ai.service;

import java.util.List;

import com.mss.shopsphere_backend.ai.dto.AiDtos.ChatMessage;

/**
 * Pluggable conversation persistence interface.
 * Uses a bounded in-memory store until MongoDB is provisioned locally;
 * swap in a Spring Data MongoDB implementation when mongodb.enabled=true.
 */
public interface ConversationStore {
    String storageMode();
    void append(String sessionId, ChatMessage message);
    List<ChatMessage> getHistory(String sessionId);
}
