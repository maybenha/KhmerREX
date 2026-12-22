package com.khmerrex.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.khmerrex.entity.UserSupportMessage;

public interface UserSupportMessageRepository extends JpaRepository<UserSupportMessage, Long> {
    List<UserSupportMessage> findByUserIdOrderByCreatedAtDesc(Long userId);
    List<UserSupportMessage> findAllByOrderByCreatedAtDesc();
}