package com.khmerrex.dto;

import java.time.Instant;
import java.util.List;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

public class ChatDtos {

    @Getter @Setter
    public static class ChatMessageRequest {
        private Long conversationId; // null starts a new conversation

        @NotBlank(message = "Message cannot be empty")
        @Size(max = 2000)
        private String message;

        private String language = "auto"; // auto | en | km
    }

    @Getter @Setter
    public static class ChatFeedbackRequest {
        @NotNull private Long messageId;
        private boolean helpful;
        @Size(max = 255) private String note;
    }

    @Getter @Setter @Builder @AllArgsConstructor @NoArgsConstructor
    public static class SourceRef {
        private String title;
        private String category;
    }

    @Getter @Setter @Builder @AllArgsConstructor @NoArgsConstructor
    public static class ChatMessageResponse {
        private Long conversationId;
        private Long messageId;
        private String answer;
        private String language;
        private List<SourceRef> sources;
        private boolean escalationRequired;
        private boolean usedFallback;
        private Instant createdAt;
    }

    @Getter @Setter @Builder @AllArgsConstructor @NoArgsConstructor
    public static class ConversationSummary {
        private Long id;
        private String title;
        private String language;
        private Instant updatedAt;
    }

    @Getter @Setter @Builder @AllArgsConstructor @NoArgsConstructor
    public static class ChatMessageView {
        private Long id;
        private String sender;
        private String message;
        private String language;
        private List<String> sources;
        private boolean escalationRequired;
        private Instant createdAt;
    }
}