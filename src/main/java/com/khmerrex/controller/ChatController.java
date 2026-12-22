package com.khmerrex.controller;

import java.util.List;
import java.util.Map;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.khmerrex.dto.ChatDtos.ChatFeedbackRequest;
import com.khmerrex.dto.ChatDtos.ChatMessageRequest;
import com.khmerrex.dto.ChatDtos.ChatMessageResponse;
import com.khmerrex.dto.ChatDtos.ChatMessageView;
import com.khmerrex.dto.ChatDtos.ConversationSummary;
import com.khmerrex.service.PanhaChatService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/chat")
@RequiredArgsConstructor
public class ChatController {

    private final PanhaChatService chatService;

    @PostMapping("/message")
    public ChatMessageResponse sendMessage(
            Authentication auth,
            @Valid @RequestBody ChatMessageRequest req) {
        return chatService.sendMessage(auth.getName(), req);
    }

    @GetMapping("/conversations")
    public List<ConversationSummary> listConversations(Authentication auth) {
        return chatService.listConversations(auth.getName());
    }

    @GetMapping("/{id}/messages")
    public List<ChatMessageView> messages(Authentication auth, @PathVariable Long id) {
        return chatService.getMessages(auth.getName(), id);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> archive(Authentication auth, @PathVariable Long id) {
        chatService.archiveConversation(auth.getName(), id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/feedback")
    public Map<String, Object> feedback(
            Authentication auth,
            @Valid @RequestBody ChatFeedbackRequest req) {
        return chatService.submitFeedback(auth.getName(), req);
    }
}