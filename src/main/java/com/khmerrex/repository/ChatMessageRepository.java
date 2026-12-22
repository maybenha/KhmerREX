package com.khmerrex.repository;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import com.khmerrex.entity.ChatMessage;

public interface ChatMessageRepository extends JpaRepository<ChatMessage, Long> {
    List<ChatMessage> findByConversationIdOrderByCreatedAtAsc(Long conversationId);
}