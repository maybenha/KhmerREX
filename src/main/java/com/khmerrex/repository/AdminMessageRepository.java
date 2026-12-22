package com.khmerrex.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.khmerrex.entity.AdminMessage;

public interface AdminMessageRepository extends JpaRepository<AdminMessage, Long> {

    List<AdminMessage> findAllByOrderBySentAtDesc();

    @Query("""
        SELECT m FROM AdminMessage m
        WHERE UPPER(m.targetUsername) = 'ALL'
           OR m.targetUserId = :userId
           OR LOWER(m.targetUsername) = LOWER(:username)
        ORDER BY m.sentAt DESC
    """)
    List<AdminMessage> findForUser(
        @Param("userId") Long userId,
        @Param("username") String username
    );
}