package com.khmerrex.controller;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import com.khmerrex.entity.User;
import com.khmerrex.entity.UserSupportMessage;
import com.khmerrex.exception.ApiException;
import com.khmerrex.repository.UserRepository;
import com.khmerrex.repository.UserSupportMessageRepository;
import com.khmerrex.service.NotificationService;

import lombok.RequiredArgsConstructor;

@RestController
@RequiredArgsConstructor
public class SupportMessageController {

    private final UserSupportMessageRepository supportRepo;
    private final UserRepository userRepo;
    private final NotificationService notificationService;

    public record CreateSupportRequest(String subject, String body) {}

    public record AdminReplyRequest(String adminReply, String status) {}

    public record SupportMessageResponse(
            Long id,
            Long userId,
            String username,
            String fullName,
            String phoneNumber,
            String subject,
            String body,
            String status,
            String adminReply,
            Instant createdAt,
            Instant repliedAt
    ) {}

    // USER: Send a message to Admin (e.g. urgent password reset request)
    @PostMapping("/api/messages/to-admin")
    public ResponseEntity<?> sendToAdmin(
            Authentication auth,
            @RequestBody CreateSupportRequest req) {
        if (auth == null) return ResponseEntity.status(401).build();
        if (req.subject() == null || req.subject().isBlank()
                || req.body() == null || req.body().isBlank()) {
            return ResponseEntity.badRequest()
                    .body(Map.of("error", "Subject and message body are required"));
        }

        User user = userRepo.findByUsername(auth.getName())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "User not found"));

        UserSupportMessage saved = supportRepo.save(UserSupportMessage.builder()
                .userId(user.getId())
                .username(user.getUsername())
                .fullName(user.getFullName())
                .phoneNumber(user.getPhoneNumber())
                .subject(req.subject().trim())
                .body(req.body().trim())
                .status("PENDING")
                .createdAt(Instant.now())
                .build());

        return ResponseEntity.status(HttpStatus.CREATED).body(toDto(saved));
    }

    // USER: List messages this user sent to Admin
    @GetMapping("/api/messages/to-admin")
    public ResponseEntity<List<SupportMessageResponse>> listMine(Authentication auth) {
        if (auth == null) return ResponseEntity.status(401).build();
        User user = userRepo.findByUsername(auth.getName())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "User not found"));

        var list = supportRepo.findByUserIdOrderByCreatedAtDesc(user.getId())
                .stream().map(this::toDto).toList();
        return ResponseEntity.ok(list);
    }

    // ADMIN: List all messages sent by users
    @GetMapping("/api/admin/user-messages")
    public List<SupportMessageResponse> listForAdmin() {
        return supportRepo.findAllByOrderByCreatedAtDesc()
                .stream().map(this::toDto).toList();
    }

    // ADMIN: Reply / resolve a user message
    @PatchMapping("/api/admin/user-messages/{id}/reply")
    public ResponseEntity<SupportMessageResponse> reply(
            @PathVariable Long id,
            @RequestBody AdminReplyRequest req) {
        UserSupportMessage msg = supportRepo.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Message not found"));

        if (req.adminReply() != null && !req.adminReply().isBlank()) {
            msg.setAdminReply(req.adminReply().trim());
        }
        String nextStatus = (req.status() != null && !req.status().isBlank())
                ? req.status().trim().toUpperCase()
                : "RESOLVED";
        msg.setStatus(nextStatus);
        msg.setRepliedAt(Instant.now());
        UserSupportMessage saved = supportRepo.save(msg);

        userRepo.findById(msg.getUserId()).ifPresent(u -> {
            try {
                notificationService.push(
                        u,
                        "SYSTEM",
                        "Admin Replied: " + msg.getSubject(),
                        msg.getAdminReply() != null
                                ? msg.getAdminReply()
                                : "Your request has been marked as " + nextStatus + "."
                );
            } catch (Exception ignored) {}
        });

        return ResponseEntity.ok(toDto(saved));
    }

    private SupportMessageResponse toDto(UserSupportMessage m) {
        return new SupportMessageResponse(
                m.getId(),
                m.getUserId(),
                m.getUsername(),
                m.getFullName(),
                m.getPhoneNumber(),
                m.getSubject(),
                m.getBody(),
                m.getStatus(),
                m.getAdminReply(),
                m.getCreatedAt(),
                m.getRepliedAt()
        );
    }
}