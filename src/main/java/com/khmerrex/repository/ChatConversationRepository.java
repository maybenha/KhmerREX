package com.khmerrex.repository;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import com.khmerrex.entity.ChatConversation;

public interface ChatConversationRepository extends JpaRepository<ChatConversation, Long> {
    List<ChatConversation> findByUserIdAndStatusOrderByUpdatedAtDesc(Long userId, String status);
    Optional<ChatConversation> findByIdAndUserId(Long id, Long userId);
}