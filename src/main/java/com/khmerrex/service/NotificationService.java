package com.khmerrex.service;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.khmerrex.dto.NotificationDtos.*;
import com.khmerrex.dto.NotificationDtos.NotificationResponse;
import com.khmerrex.entity.Notification;
import com.khmerrex.entity.User;
import com.khmerrex.repository.NotificationRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class NotificationService {

    private final NotificationRepository repo;

    @Transactional
    public Notification push(User user, String type, String title, String body) {
        return repo.save(Notification.builder()
                .user(user)
                .type(type)
                .title(title)
                .body(body)
                .build());
    }

    @Transactional(readOnly = true)
    public List<NotificationResponse> list(Long userId) {
        return repo.findByUserIdOrderByCreatedAtDesc(userId).stream()
                .map(n -> NotificationResponse.builder()
                        .id(n.getId())
                        .type(n.getType())
                        .title(n.getTitle())
                        .body(n.getBody())
                        .read(n.isReadFlag())
                        .createdAt(n.getCreatedAt())
                        .build())
                .toList();
    }

    @Transactional(readOnly = true)
    public long unread(Long userId) {
        return repo.countByUserIdAndReadFlagFalse(userId);
    }

    @Transactional
    public void markRead(Long userId, Long notifId) {
        repo.findById(notifId).ifPresent(n -> {
            if (n.getUser().getId().equals(userId) && !n.isReadFlag()) {
                n.setReadFlag(true);
                repo.save(n);
            }
        });
    }

    @Transactional
    public void markAllRead(Long userId) {
        List<Notification> unreadList = repo.findByUserIdAndReadFlagFalse(userId);
        if (unreadList.isEmpty()) return;
        unreadList.forEach(n -> n.setReadFlag(true));
        repo.saveAll(unreadList);
    }
}