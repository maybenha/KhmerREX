package com.khmerrex.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

public class GoalDtos {

    @Getter @Setter
    public static class CreateGoalRequest {
        @NotBlank private String name;
        private String description;
        @NotNull @DecimalMin("0.01") private BigDecimal targetAmount;
        @NotBlank private String currency;
        private Long linkedCardId;
        private LocalDate targetDate;
    }

    @Getter @Setter
    public static class ContributeRequest {
        @NotNull @DecimalMin("0.01") private BigDecimal amount;
    }

    @Getter @Setter @Builder @AllArgsConstructor @NoArgsConstructor
    public static class GoalResponse {
        private Long id;
        private String name;
        private String description;
        private BigDecimal targetAmount;
        private BigDecimal currentAmount;
        private String currency;
        private Long linkedCardId;
        private LocalDate targetDate;
        private String status;
        private double percentage;
        private boolean returnedToWallet;
        private Instant returnedAt;
        private Instant createdAt;
    }
}