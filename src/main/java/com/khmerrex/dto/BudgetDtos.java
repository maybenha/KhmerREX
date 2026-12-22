package com.khmerrex.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

public class BudgetDtos {

    @Getter @Setter
    public static class CreateBudgetRequest {
        // Optional: defaults to "Overall" when omitted
        private String category;
        @Size(max = 255) private String description;
        @NotNull @DecimalMin("0.01") private BigDecimal monthlyLimit;
        @NotBlank private String currency;
        @NotBlank private String periodType;      // DAY | WEEK | MONTH
        @NotNull private LocalDate periodStart;   // exact start date chosen by user
    }

    @Getter @Setter
    public static class UpdateBudgetRequest {
        @DecimalMin("0.01") private BigDecimal monthlyLimit;
        @Size(max = 255) private String description;
    }

    @Getter @Setter @Builder @AllArgsConstructor @NoArgsConstructor
    public static class BudgetResponse {
        private Long id;
        private String category;
        private String description;
        private BigDecimal monthlyLimit;
        private BigDecimal spentThisMonth; // spent in period
        private double percentageUsed;
        private String currency;
        private String periodType;
        private LocalDate periodStart;
        private LocalDate periodEnd;
        private int lastAlertedThreshold;
        private boolean refunded;
        private Instant updatedAt;
    }

    @Getter @Setter @Builder @AllArgsConstructor @NoArgsConstructor
    public static class BudgetHistoryItem {
        private Long id;
        private String category;
        private String description;
        private BigDecimal limit;
        private BigDecimal spent;
        private double percentageUsed;
        private String currency;
        private String periodType;
        private LocalDate periodStart;
        private LocalDate periodEnd;
        private boolean active;
        private boolean refunded;
    }
}