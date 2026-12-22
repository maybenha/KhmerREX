package com.khmerrex.dto;

import lombok.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public class AnalyticsDtos {

    @Getter @Setter @Builder @AllArgsConstructor @NoArgsConstructor
    public static class Summary {
        private BigDecimal totalBalance;
        private BigDecimal totalIncome;
        private BigDecimal totalExpenses;
        private BigDecimal net;
        private int activeCardCount;
        private int transactionCount;
    }

    @Getter @Setter @Builder @AllArgsConstructor @NoArgsConstructor
    public static class PeriodPoint {
        private String label;       // "2025-11-11" or "2025-11" or "2025"
        private BigDecimal income;
        private BigDecimal expense;
        private BigDecimal net;
    }

    @Getter @Setter @Builder @AllArgsConstructor @NoArgsConstructor
    public static class CategoryBreakdown {
        private String category;
        private BigDecimal amount;
        private double percentage;
    }

    @Getter @Setter @Builder @AllArgsConstructor @NoArgsConstructor
    public static class GrowthPoint {
        private String label;
        private BigDecimal balance;
    }

    @Getter @Setter @Builder @AllArgsConstructor @NoArgsConstructor
    public static class AnalyticsBundle {
        private Summary summary;
        private List<PeriodPoint> daily;
        private List<PeriodPoint> monthly;
        private List<PeriodPoint> yearly;
        private List<CategoryBreakdown> expenseByCategory;
        private List<CategoryBreakdown> incomeByCategory;
        private List<GrowthPoint> walletGrowth;
    }
}