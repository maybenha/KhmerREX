package com.khmerrex.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.khmerrex.entity.AdminMessageRead;

public interface AdminMessageReadRepository extends JpaRepository<AdminMessageRead, Long> {
    boolean existsByMessageIdAndUserId(Long messageId, Long userId);
    List<AdminMessageRead> findByUserId(Long userId);
}