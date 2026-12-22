package com.khmerrex.entity;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "budgets", indexes = {
    @Index(name = "idx_budget_user", columnList = "user_id"),
    @Index(name = "idx_budget_period", columnList = "user_id,period_type,period_start")
})
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class Budget {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(nullable = false, length = 60)
    private String category;

    @Column(length = 255)
    private String description;

    @Column(nullable = false, precision = 19, scale = 4)
    private BigDecimal monthlyLimit; // reused as "period limit"

    @Column(nullable = false, length = 10)
    @Builder.Default
    private String currency = "USD";

    // DAY, WEEK, MONTH
    @Column(nullable = false, length = 10)
    @Builder.Default
    private String periodType = "MONTH";

    // For DAY: the day itself. For WEEK: Monday of the week. For MONTH: 1st of month.
    @Column(nullable = false)
    private LocalDate periodStart;

    // Inclusive end date (DAY = same as start, WEEK = start+6, MONTH = last day)
    @Column(nullable = false)
    private LocalDate periodEnd;

    @Column(nullable = false)
    @Builder.Default
    private int lastAlertedThreshold = 0;

    @Column(name = "refunded")
    @Builder.Default
    private Boolean refunded = false;

    @Column(nullable = false, updatable = false)
    @Builder.Default
    private Instant createdAt = Instant.now();

    @Column(nullable = false)
    @Builder.Default
    private Instant updatedAt = Instant.now();

    @PreUpdate
    public void preUpdate() { this.updatedAt = Instant.now(); }
}