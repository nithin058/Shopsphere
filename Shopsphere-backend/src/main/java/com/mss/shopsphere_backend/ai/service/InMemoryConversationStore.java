package com.mss.shopsphere_backend.ai.service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Component;

import com.mss.shopsphere_backend.ai.dto.AiDtos.ChatMessage;

/**
 * Bounded, thread-safe in-memory conversation store used while MongoDB is offline.
 * Retains up to 100 sessions and 40 messages per session to prevent unbounded memory growth.
 */
@Component
public class InMemoryConversationStore implements ConversationStore {

    private static final int MAX_SESSIONS = 100;
    private static final int MAX_MESSAGES_PER_SESSION = 40;

    private final Map<String, List<ChatMessage>> store = Collections.synchronizedMap(
        new LinkedHashMap<>(32, 0.75f, true) {
            @Override
            protected boolean removeEldestEntry(Map.Entry<String, List<ChatMessage>> eldest) {
                return size() > MAX_SESSIONS;
            }
        }
    );

    @Override
    public String storageMode() {
        return "IN_MEMORY_FALLBACK (MongoDB offline)";
    }

    @Override
    public void append(String sessionId, ChatMessage message) {
        List<ChatMessage> list = store.computeIfAbsent(
            sessionId, k -> Collections.synchronizedList(new ArrayList<>()));
        synchronized (list) {
            list.add(message);
            while (list.size() > MAX_MESSAGES_PER_SESSION) {
                list.remove(0);
            }
        }
    }

    @Override
    public List<ChatMessage> getHistory(String sessionId) {
        List<ChatMessage> list = store.get(sessionId);
        if (list == null) return List.of();
        synchronized (list) {
            return new ArrayList<>(list);
        }
    }
}
