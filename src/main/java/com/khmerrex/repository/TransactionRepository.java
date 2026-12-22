package com.khmerrex.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.khmerrex.entity.Transaction;

public interface TransactionRepository extends JpaRepository<Transaction, Long> {
    
    // Used by SyncService
    Optional<Transaction> findByClientTxnId(String clientTxnId);
    Optional<Transaction> findTopByOrderByIdDesc();
    
    // Used by TransactionService (Data Isolation)
    List<Transaction> findByUserIdOrderByTxnDateDesc(Long userId);
    List<Transaction> findByUserIdAndSourceCardIdOrUserIdAndDestinationCardIdOrderByTxnDateDesc(
            Long userId1, Long sourceCardId, Long userId2, Long destinationCardId);
}