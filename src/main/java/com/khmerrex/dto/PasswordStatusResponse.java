package com.khmerrex.dto;

import java.time.Instant;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter @Setter @Builder @AllArgsConstructor @NoArgsConstructor
public class PasswordStatusResponse {
    private boolean canChange;
    private Instant lastChangedAt;
    private Instant nextAllowedAt;
    private long daysRemaining;
}