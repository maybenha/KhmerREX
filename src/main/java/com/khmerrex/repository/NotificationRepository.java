package com.khmerrex.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.khmerrex.entity.Notification;

public interface NotificationRepository extends JpaRepository<Notification, Long> {
    long countByUserIdAndReadFlagFalse(Long userId);
    List<Notification> findByUserIdOrderByCreatedAtDesc(Long userId);
    List<Notification> findByUserIdAndReadFlagFalse(Long userId);
}