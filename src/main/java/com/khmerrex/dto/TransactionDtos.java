package com.khmerrex.dto;

import java.math.BigDecimal;
import java.time.Instant;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

public class TransactionDtos {

    @Getter @Setter
    public static class CreateTransactionRequest {
        @NotBlank private String clientTxnId;
        // FIX: Removed @NotBlank — the controller injects this for /income and /expenses
        private String type;
        @NotNull  private Long cardId;
        @NotNull @DecimalMin(value = "0.0001") private BigDecimal amount;
        @NotBlank private String currency;
        private String category;
        @Size(max = 255) private String description;
        private String recipientName;
        private String recipientPhone;
        private Instant txnDate;
    }

    @Getter @Setter
    public static class TransferRequest {
        @NotBlank private String clientTxnId;
        @NotNull private Long sourceCardId;
        @NotNull private Long destinationCardId;
        @NotNull @DecimalMin(value = "0.0001") private BigDecimal amount;
        @NotBlank private String currency;
        private String category;
        @Size(max = 255) private String description;
        private Instant txnDate;
    }

     @Getter @Setter @Builder @AllArgsConstructor @NoArgsConstructor
    public static class TransactionResponse {
        private Long id;
        private Long userId; // <-- ADDED
        private String reference;
        private String clientTxnId;
        private String type;
        private BigDecimal amount;
        private String currency;
        private String category;
        private String description;
        private String recipientName;
        private String recipientPhone;
        private Long sourceCardId;
        private Long destinationCardId;
        private String status;
        private Instant txnDate;
    }

    @Getter @Setter @Builder @AllArgsConstructor @NoArgsConstructor
    public static class LedgerEntryResponse {
        private Long id;
        private Long cardId;
        private Long transactionId;
        private BigDecimal delta;
        private BigDecimal balanceAfter;
        private String reason;
        private Instant createdAt;
    }
}