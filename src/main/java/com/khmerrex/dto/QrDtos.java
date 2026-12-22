package com.khmerrex.dto;

import jakarta.validation.constraints.*;
import lombok.*;
import java.math.BigDecimal;
import java.time.Instant;

public class QrDtos {

    /** Returned when a payer scans a QR — safe public info only. */
    @Getter @Setter @Builder @AllArgsConstructor @NoArgsConstructor
    public static class WalletQrInfo {
        private String qrToken;
        private Long cardId;
        private String cardName;
        private String maskedCardNumber;
        private String ownerDisplayName; // e.g. "Sok D."
        private String currency;
        private String cardType;
    }

    /** Full QR payload embedded into the QR image (short, opaque). */
    @Getter @Setter @Builder @AllArgsConstructor @NoArgsConstructor
    public static class WalletQrPayload {
        private String qrToken;
        private String deepLink; // khmerrex://pay?token=...
        private Instant issuedAt;
    }

    @Getter @Setter
    public static class ResolveQrRequest {
        @NotBlank private String qrToken;
    }

    @Getter @Setter
    public static class QrPaymentRequest {
        @NotBlank private String clientTxnId;
        @NotBlank private String recipientQrToken;
        @NotNull private Long sourceCardId;
        @NotNull @DecimalMin(value = "0.0001") private BigDecimal amount;
        @NotBlank private String currency;
        @Size(max = 255) private String description;
        private String category;
    }
}