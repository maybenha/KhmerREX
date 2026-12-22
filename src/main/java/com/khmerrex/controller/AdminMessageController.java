package com.khmerrex.controller;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import com.khmerrex.entity.AdminMessage;
import com.khmerrex.entity.AdminMessageRead;
import com.khmerrex.entity.User;
import com.khmerrex.repository.AdminMessageReadRepository;
import com.khmerrex.repository.AdminMessageRepository;
import com.khmerrex.repository.UserRepository;

@RestController
public class AdminMessageController {

    private final AdminMessageRepository messageRepo;
    private final AdminMessageReadRepository readRepo;
    private final UserRepository userRepo;

    public AdminMessageController(
            AdminMessageRepository messageRepo,
            AdminMessageReadRepository readRepo,
            UserRepository userRepo
    ) {
        this.messageRepo = messageRepo;
        this.readRepo = readRepo;
        this.userRepo = userRepo;
    }

    public record SendMessageRequest(
            String targetUsername,
            String title,
            String body
    ) {}

    public record AdminMessageResponse(
            Long id,
            String targetUsername,
            String senderName,
            String title,
            String body,
            boolean isRead,
            Instant sentAt
    ) {}

    // 1. ADMIN: Send a message to a specific user or "ALL"
    @PostMapping("/api/admin/messages")
    public ResponseEntity<?> sendMessage(
            Authentication auth,
            @RequestBody SendMessageRequest req
    ) {
        if (req.title() == null || req.title().isBlank()
                || req.body() == null || req.body().isBlank()) {
            return ResponseEntity.badRequest()
                    .body(Map.of("error", "Title and message body are required"));
        }

        String authUsername = (auth != null && auth.getName() != null)
                ? auth.getName()
                : "admin";

        Optional<User> adminAsUser = userRepo.findByUsername(authUsername);
        Long senderId = adminAsUser.map(User::getId).orElse(0L);
        String senderName = adminAsUser
                .map(u -> (u.getFullName() != null && !u.getFullName().isBlank())
                        ? u.getFullName()
                        : u.getUsername())
                .orElse("admin".equalsIgnoreCase(authUsername) ? "System Admin" : authUsername);

        String rawTarget = (req.targetUsername() == null || req.targetUsername().isBlank())
                ? "ALL"
                : req.targetUsername().trim();
        if (rawTarget.startsWith("@")) {
            rawTarget = rawTarget.substring(1).trim();
        }

        AdminMessage msg = new AdminMessage();
        msg.setSenderId(senderId);
        msg.setSenderName(senderName);
        msg.setTitle(req.title().trim());
        msg.setBody(req.body().trim());
        msg.setSentAt(Instant.now());

        if ("ALL".equalsIgnoreCase(rawTarget)) {
            msg.setTargetUsername("ALL");
            msg.setTargetUserId(null);
        } else {
            Optional<User> target = userRepo.findByUsername(rawTarget);
            if (target.isEmpty()) {
                return ResponseEntity.status(HttpStatus.NOT_FOUND)
                        .body(Map.of("error", "Target user @" + rawTarget + " not found"));
            }
            msg.setTargetUserId(target.get().getId());
            msg.setTargetUsername(target.get().getUsername());
        }

        AdminMessage saved = messageRepo.save(msg);
        return ResponseEntity.status(HttpStatus.CREATED).body(toDto(saved, false));
    }

    // 2. ADMIN: List all messages sent by admins
    @GetMapping("/api/admin/messages")
    public List<AdminMessageResponse> listSentMessages() {
        return messageRepo.findAllByOrderBySentAtDesc().stream()
                .map(m -> toDto(m, true))
                .toList();
    }

    // 3. USER: Fetch all admin messages addressed to this user or ALL
    @GetMapping("/api/messages/admin")
    public List<AdminMessageResponse> listForCurrentUser(Authentication auth) {
        User currentUser = userRepo.findByUsername(auth.getName())
                .orElseThrow(() -> new RuntimeException("User not found"));

        Set<Long> readIds = readRepo.findByUserId(currentUser.getId()).stream()
                .map(AdminMessageRead::getMessageId)
                .collect(Collectors.toSet());

        return messageRepo.findForUser(currentUser.getId(), currentUser.getUsername())
                .stream()
                .map(m -> toDto(m, readIds.contains(m.getId())))
                .toList();
    }

    // 4. USER: Mark a message as read
    @PatchMapping("/api/messages/admin/{id}/read")
    public ResponseEntity<?> markAsRead(
            Authentication auth,
            @PathVariable Long id
    ) {
        User currentUser = userRepo.findByUsername(auth.getName())
                .orElseThrow(() -> new RuntimeException("User not found"));

        if (!messageRepo.existsById(id)) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(Map.of("error", "Message not found"));
        }

        if (!readRepo.existsByMessageIdAndUserId(id, currentUser.getId())) {
            AdminMessageRead r = new AdminMessageRead();
            r.setMessageId(id);
            r.setUserId(currentUser.getId());
            r.setReadAt(Instant.now());
            readRepo.save(r);
        }

        return ResponseEntity.ok(Map.of("status", "read"));
    }

    private AdminMessageResponse toDto(AdminMessage m, boolean isRead) {
        return new AdminMessageResponse(
                m.getId(),
                m.getTargetUsername(),
                m.getSenderName(),
                m.getTitle(),
                m.getBody(),
                isRead,
                m.getSentAt()
        );
    }
}