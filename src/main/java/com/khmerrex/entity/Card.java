package com.khmerrex.entity;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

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
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "cards",
        indexes = @Index(name = "idx_card_user", columnList = "user_id"))
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class Card {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(nullable = false, unique = true, length = 30)
    private String cardNumber;

    @Column(length = 255)
    private String description;

    @Builder.Default
    @Column(nullable = false, length = 30)
    private String cardType = "SAVING";

    @Builder.Default
    @Column(nullable = false, precision = 19, scale = 4)
    private BigDecimal balance = BigDecimal.ZERO;

    @Builder.Default
    @Column(nullable = false, length = 10)
    private String currency = "USD";

    @Builder.Default
    @Column(nullable = false, length = 30)
    private String gradientTheme = "OCEAN_BLUE";

    @Builder.Default
    @Column(nullable = false, unique = true, length = 64)
    private String qrToken = UUID.randomUUID().toString();

    @Builder.Default
    @Column(nullable = false, length = 20)
    private String status = "ACTIVE";

    // FIXED: Removed @Builder.Default so @PrePersist handles the timestamps
    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    // FIXED: Removed @Builder.Default so @PrePersist handles the timestamps
    @Column(nullable = false)
    private Instant updatedAt;

    @PrePersist
    void prePersist() {
        Instant now = Instant.now();
        if (createdAt == null) createdAt = now;
        if (updatedAt == null) updatedAt = now;
        if (qrToken == null) qrToken = UUID.randomUUID().toString();
    }

    @PreUpdate
    void preUpdate() {
        this.updatedAt = Instant.now();
    }
}