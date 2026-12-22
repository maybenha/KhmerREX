package com.khmerrex.entity;

import java.math.BigDecimal;
import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "transactions",
        indexes = {
                @Index(name = "idx_tx_user", columnList = "user_id"),
                @Index(name = "idx_tx_card", columnList = "source_card_id"),
                @Index(name = "idx_tx_date", columnList = "txnDate"),
                @Index(name = "idx_tx_client", columnList = "clientTxnId", unique = true)
        })
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class Transaction {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 40)
    private String reference;

    @Column(nullable = false, unique = true, length = 64)
    private String clientTxnId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(nullable = false, length = 20)
    private String type;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "source_card_id")
    private Card sourceCard;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "destination_card_id")
    private Card destinationCard;

    @Column(nullable = false, precision = 19, scale = 4)
    private BigDecimal amount;

    @Builder.Default
    @Column(nullable = false, length = 10)
    private String currency = "USD";

    @Column(length = 60)
    private String category;

    @Column(length = 255)
    private String description;

    private String recipientName;
    private String recipientPhone;

    @Builder.Default
    @Column(length = 20)
    private String status = "COMPLETED";

    // REMOVED the = Instant.now() initializer; @PrePersist handles it
    @Column(nullable = false)
    private Instant txnDate;

    // REMOVED the = Instant.now() initializer; @PrePersist handles it
    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    // THIS IS THE FIX: Ensures timestamps are never null when saving
    @PrePersist
    void prePersist() {
        Instant now = Instant.now();
        if (txnDate == null) txnDate = now;
        if (createdAt == null) createdAt = now;
    }
}