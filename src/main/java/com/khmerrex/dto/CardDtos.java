package com.khmerrex.dto;

import java.math.BigDecimal;
import java.time.Instant;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

public class CardDtos {

    @Getter @Setter
    public static class CreateCardRequest {
        @NotBlank @Size(max = 100)
        private String name;

        @Size(max = 255)
        private String description;

        @NotBlank
        private String cardType;

        @NotBlank
        private String gradientTheme;

        @NotBlank
        private String currency;

        @PositiveOrZero(message = "Initial balance cannot be negative")
        private BigDecimal initialBalance;
    }

    @Getter @Setter
    public static class UpdateCardRequest {
        @Size(max = 100)
        private String name;

        @Size(max = 255)
        private String description;

        private String cardType;

        private String gradientTheme;
    }

    @Getter @Setter
    public static class AmountRequest {
        @NotNull(message = "Amount is required")
        @Positive(message = "Amount must be greater than zero")
        private BigDecimal amount;

        @Size(max = 255, message = "Description must be at most 255 characters")
        private String description;

        private Instant txnDate;

        private String clientTxnId;
    }

    @Getter @Setter @Builder @AllArgsConstructor @NoArgsConstructor
    public static class CardResponse {
        private Long id;
        private Long userId;
        private String name;
        private String cardNumber;
        private String description;
        private String cardType;
        private BigDecimal balance;
        private String currency;
        private String gradientTheme;
        private String status;
        private String qrToken;
        private Instant createdAt;
        private Instant updatedAt;
    }
}