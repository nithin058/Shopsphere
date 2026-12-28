package com.mss.shopsphere_backend.ai.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import com.mss.shopsphere_backend.ai.dto.AiDtos.*;
import com.mss.shopsphere_backend.ai.service.AiChatService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1/chat")
public class AiChatController {

    private final AiChatService aiChatService;

    public AiChatController(AiChatService aiChatService) {
        this.aiChatService = aiChatService;
    }

    @PostMapping
    public ResponseEntity<ChatResponse> chat(@Valid @RequestBody ChatRequest request) {
        return ResponseEntity.ok(aiChatService.chat(request));
    }

    @GetMapping("/conversations/{sessionId}")
    public ResponseEntity<ConversationHistory> getHistory(@PathVariable String sessionId) {
        return ResponseEntity.ok(aiChatService.getHistory(sessionId));
    }
}
