package com.khmerrex.entity;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Embeddable;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "financial_reports",
        indexes = @Index(name = "idx_report_user_gen", columnList = "user_id, generated_at"))
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class FinancialReport {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(nullable = false, length = 160)
    private String fileName;

    @Column(nullable = false, length = 20)
    private String period; // DAY, WEEK, MONTH, YEAR

    @Column(nullable = false, length = 100)
    private String periodRangeLabel;

    @Column(name = "generated_at", nullable = false)
    private Instant generatedAt;

    @Column(nullable = false, length = 120)
    private String cardName;

    @Column(nullable = false, precision = 19, scale = 4)
    private BigDecimal cardBalance;

    @Column(nullable = false, precision = 19, scale = 4)
    private BigDecimal goalsFunded;

    @Column(nullable = false, precision = 19, scale = 4)
    private BigDecimal budgetsAllocated;

    @Column(nullable = false, precision = 19, scale = 4)
    private BigDecimal periodIncome;

    @Column(nullable = false, precision = 19, scale = 4)
    private BigDecimal periodExpense;

    @Column(nullable = false, precision = 19, scale = 4)
    private BigDecimal periodNet;

    @Column(nullable = false, precision = 19, scale = 4)
    private BigDecimal overallIncome;

    @Column(nullable = false, precision = 19, scale = 4)
    private BigDecimal overallExpense;

    @Column(nullable = false, precision = 19, scale = 4)
    private BigDecimal overallNet;

    @Column(nullable = false)
    private int periodTxnCount;

    @Column(nullable = false)
    private int overallTxnCount;

    @Builder.Default
    @ElementCollection(fetch = FetchType.LAZY)
    @CollectionTable(name = "financial_report_expense_categories",
            joinColumns = @JoinColumn(name = "report_id"))
    @OrderColumn(name = "sort_order")
    private List<ReportCategoryEmbeddable> expenseCategories = new ArrayList<>();

    @Builder.Default
    @ElementCollection(fetch = FetchType.LAZY)
    @CollectionTable(name = "financial_report_income_categories",
            joinColumns = @JoinColumn(name = "report_id"))
    @OrderColumn(name = "sort_order")
    private List<ReportCategoryEmbeddable> incomeCategories = new ArrayList<>();

    @Builder.Default
    @ElementCollection(fetch = FetchType.LAZY)
    @CollectionTable(name = "financial_report_transactions",
            joinColumns = @JoinColumn(name = "report_id"))
    @OrderColumn(name = "sort_order")
    private List<ReportTxnEmbeddable> transactions = new ArrayList<>();

    @Embeddable
    @Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
    public static class ReportCategoryEmbeddable {
        @Column(length = 100)
        private String category;

        @Column(precision = 19, scale = 4)
        private BigDecimal amount;

        private double percentage;
    }

    @Embeddable
    @Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
    public static class ReportTxnEmbeddable {
        @Column(name = "txn_date")
        private Instant txnDate;

        @Column(length = 255)
        private String title;

        @Column(length = 100)
        private String category;

        @Column(name = "txn_type", length = 30)
        private String txnType;

        @Column(precision = 19, scale = 4)
        private BigDecimal amount;

        @Column(name = "is_income")
        private Boolean isIncome;
    }
}