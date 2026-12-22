package com.khmerrex.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

public class FinancialReportDtos {

    @Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
    public static class CategoryBreakdownItem {
        private String category;
        private BigDecimal amount;
        private double percentage;
    }

    @Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
    public static class ReportTxnEntryItem {
        private Instant date;
        private String title;
        private String category;
        private String type;
        private BigDecimal amount;
        private Boolean isIncome;
    }

    @Getter @Setter @NoArgsConstructor @AllArgsConstructor
    public static class SaveReportRequest {
        @NotBlank private String fileName;
        @NotBlank private String period;
        @NotBlank private String periodRangeLabel;
        private Instant generatedAt;
        @NotBlank private String cardName;
        @NotNull private BigDecimal cardBalance;
        @NotNull private BigDecimal goalsFunded;
        @NotNull private BigDecimal budgetsAllocated;
        @NotNull private BigDecimal periodIncome;
        @NotNull private BigDecimal periodExpense;
        @NotNull private BigDecimal periodNet;
        @NotNull private BigDecimal overallIncome;
        @NotNull private BigDecimal overallExpense;
        @NotNull private BigDecimal overallNet;
        private int periodTxnCount;
        private int overallTxnCount;
        private List<CategoryBreakdownItem> expenseCategories;
        private List<CategoryBreakdownItem> incomeCategories;
        private List<ReportTxnEntryItem> transactions;
    }

    @Getter @Setter @Builder @AllArgsConstructor @NoArgsConstructor
    public static class ReportResponse {
        private Long id;
        private String fileName;
        private String period;
        private String periodRangeLabel;
        private Instant generatedAt;
        private String cardName;
        private BigDecimal cardBalance;
        private BigDecimal goalsFunded;
        private BigDecimal budgetsAllocated;
        private BigDecimal periodIncome;
        private BigDecimal periodExpense;
        private BigDecimal periodNet;
        private BigDecimal overallIncome;
        private BigDecimal overallExpense;
        private BigDecimal overallNet;
        private int periodTxnCount;
        private int overallTxnCount;
        private List<CategoryBreakdownItem> expenseCategories;
        private List<CategoryBreakdownItem> incomeCategories;
        private List<ReportTxnEntryItem> transactions;
    }
}