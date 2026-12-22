package com.khmerrex.dto;

import jakarta.validation.constraints.*;
import lombok.*;
import java.time.Instant;

public class NotificationDtos {

    @Getter @Setter @Builder @AllArgsConstructor @NoArgsConstructor
    public static class NotificationResponse {
        private Long id;
        private String type;
        private String title;
        private String body;
        private boolean read;
        private Instant createdAt;
    }

    @Getter @Setter @Builder @AllArgsConstructor @NoArgsConstructor
    public static class UnreadCount {
        private long count;
    }
}