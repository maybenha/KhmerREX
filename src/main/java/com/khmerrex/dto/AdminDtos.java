package com.khmerrex.dto;

import jakarta.validation.constraints.*;
import lombok.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public class AdminDtos {

    @Getter @Setter
    public static class AdminLoginRequest {
        @NotBlank private String username;
        @NotBlank private String password;
    }

    @Getter @Setter
    public static class UpdateUserStatusRequest {
        @NotBlank private String status;  // ACTIVE, SUSPENDED
    }

    @Getter @Setter @Builder @AllArgsConstructor @NoArgsConstructor
    public static class AdminUserView {
        private Long id;
        private String username;
        private String fullName;
        private String email;
        private String phoneNumber;
        private String status;
        private boolean enabled;
        private int failedAttempts;
        private Instant createdAt;
        private int cardCount;
        private int txnCount;

        // UserProfile fields
        private String avatarUrl;
        private String gender;
        private String placeOfBirth;
        private LocalDate dateOfBirth;
        private String occupation;
        private String identityCardNumber;
        private String nationality;
        private String address;
        private String telegramUsername;
        private String facebookUsername;
        private String instagramUsername;
    }

    @Getter @Setter @Builder @AllArgsConstructor @NoArgsConstructor
    public static class AdminCardView {
        private Long id;
        private String name;
        private String cardNumber;
        private String cardType;
        private BigDecimal balance;
        private String currency;
        private String status;
        private String gradientTheme;
    }

    @Getter @Setter @Builder @AllArgsConstructor @NoArgsConstructor
    public static class AdminTxView {
        private Long id;
        private String reference;
        private String type;
        private BigDecimal amount;
        private String currency;
        private String status;
        private String userName;
        private String sourceCardName;
        private String destinationCardName;
        private Instant txnDate;
    }

    @Getter @Setter @Builder @AllArgsConstructor @NoArgsConstructor
    public static class DashboardStats {
        private long totalUsers;
        private long activeUsers;
        private long suspendedUsers;
        private long totalCards;
        private long totalTransactions;
        private long incomeCount;
        private long expenseCount;
        private BigDecimal totalIncome;
        private BigDecimal totalExpense;
        private long pendingFunding;
    }

    @Getter @Setter @Builder @AllArgsConstructor @NoArgsConstructor
    public static class TimeSeriesPoint {
        private String label;
        private long count;
        private BigDecimal value;
    }

    @Getter @Setter @Builder @AllArgsConstructor @NoArgsConstructor
    public static class DashboardBundle {
        private DashboardStats stats;
        private List<TimeSeriesPoint> userGrowth;
        private List<TimeSeriesPoint> dailyTx;
        private List<TimeSeriesPoint> monthlyTx;
        private List<TimeSeriesPoint> incomeSeries;
        private List<TimeSeriesPoint> expenseSeries;
    }

    @Getter @Setter @Builder @AllArgsConstructor @NoArgsConstructor
    public static class ActivityLogView {
        private Long id;
        private String actorType; // ADMIN, USER, SYSTEM
        private String actorName;
        private String action;
        private String detail;
        private String ipAddress;
        private Instant createdAt;
    }

    @Getter @Setter @Builder @AllArgsConstructor @NoArgsConstructor
    public static class FundingRequestView {
        private Long id;
        private Long userId;
        private String username;
        private Long cardId;
        private String cardName;
        private BigDecimal requestedAmount;
        private BigDecimal approvedAmount;
        private String currency;
        private String status;
        private String reference;
        private String note;
        private Instant createdAt;
        private Instant processedAt;
    }
}