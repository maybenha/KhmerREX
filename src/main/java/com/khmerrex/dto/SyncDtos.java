package com.khmerrex.dto;

import jakarta.validation.constraints.*;
import lombok.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public class SyncDtos {

    @Getter @Setter
    public static class OfflineTransaction {
        @NotBlank private String clientTxnId;
        @NotBlank private String type;           // INCOME, EXPENSE, TRANSFER
        private Long sourceCardId;
        private Long destinationCardId;
        @NotNull @DecimalMin(value = "0.0001") private BigDecimal amount;
        @NotBlank private String currency;
        private String category;
        private String description;
        private String recipientName;
        private String recipientPhone;
        private Instant txnDate;
    }

    @Getter @Setter
    public static class SyncBatchRequest {
        @NotEmpty private List<OfflineTransaction> transactions;
    }

    @Getter @Setter @Builder @AllArgsConstructor @NoArgsConstructor
    public static class SyncResult {
        private String clientTxnId;
        private String status;            // SYNCED, DUPLICATE, REJECTED
        private Long serverTransactionId;
        private String serverReference;
        private String error;
    }

    @Getter @Setter @Builder @AllArgsConstructor @NoArgsConstructor
    public static class SyncBatchResponse {
        private List<SyncResult> results;
        private int accepted;
        private int rejected;
        private int duplicates;
    }

    @Getter @Setter @Builder @AllArgsConstructor @NoArgsConstructor
    public static class CardSnapshot {
        private Long id;
        private BigDecimal balance;
        private BigDecimal lastServerBalance;
        private String currency;
        private Instant updatedAt;
    }

    @Getter @Setter @Builder @AllArgsConstructor @NoArgsConstructor
    public static class SyncChangesResponse {
        private List<CardSnapshot> cards;
        private Instant serverTime;
        private Long lastTransactionId;
    }
}