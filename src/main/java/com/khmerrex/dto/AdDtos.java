package com.khmerrex.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;
import java.time.Instant;

public class AdDtos {

    @Getter @Setter
    public static class SaveAdRequest {
        @NotBlank(message = "Title is required")
        private String title;

        @NotBlank(message = "Description is required")
        private String description;

        @NotBlank(message = "Poster image URL is required")
        private String posterUrl;

        private String socialThumbnailUrl;

        private String socialPlatform; // YOUTUBE, FACEBOOK, TIKTOK, OTHER

        private String socialDescription;

        @NotBlank(message = "Video or social link URL is required")
        private String videoUrl;

        private Boolean active = true;

        private Integer displayOrder = 0;
    }

    @Getter @Setter @Builder @AllArgsConstructor @NoArgsConstructor
    public static class AdView {
        private Long id;
        private String title;
        private String description;
        private String posterUrl;
        private String socialThumbnailUrl;
        private String socialPlatform;
        private String socialDescription;
        private String videoUrl;
        private boolean active;
        private int displayOrder;
        private Instant createdAt;
        private Instant updatedAt;
    }
}