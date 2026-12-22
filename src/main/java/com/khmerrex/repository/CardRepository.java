package com.khmerrex.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.khmerrex.entity.Card;

public interface CardRepository extends JpaRepository<Card, Long> {
    List<Card> findByUserIdAndStatus(Long userId, String status);
    Optional<Card> findByIdAndUserId(Long id, Long userId);
    boolean existsByCardNumber(String cardNumber);
}