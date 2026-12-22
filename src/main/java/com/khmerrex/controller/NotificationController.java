package com.khmerrex.controller;

import com.khmerrex.dto.NotificationDtos.*;
import com.khmerrex.service.CardService;
import com.khmerrex.service.NotificationService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/notifications")
@RequiredArgsConstructor
public class NotificationController {

    private final NotificationService svc;
    private final CardService cardService;

    @GetMapping
    public List<NotificationResponse> list(Authentication auth) {
        Long uid = cardService.requireUser(auth.getName()).getId();
        return svc.list(uid);
    }

    @GetMapping("/unread-count")
    public UnreadCount unread(Authentication auth) {
        Long uid = cardService.requireUser(auth.getName()).getId();
        return UnreadCount.builder().count(svc.unread(uid)).build();
    }

    @PatchMapping("/{id}/read")
    public ResponseEntity<Void> markRead(Authentication auth, @PathVariable Long id) {
        svc.markRead(cardService.requireUser(auth.getName()).getId(), id);
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/read-all")
    public ResponseEntity<Void> markAll(Authentication auth) {
        svc.markAllRead(cardService.requireUser(auth.getName()).getId());
        return ResponseEntity.noContent().build();
    }
}