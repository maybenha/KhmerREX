package com.khmerrex.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.khmerrex.entity.ChatFeedback;

public interface ChatFeedbackRepository extends JpaRepository<ChatFeedback, Long> {}