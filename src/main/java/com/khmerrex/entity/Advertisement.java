package com.khmerrex.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.Instant;

@Entity
@Table(name = "advertisements")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class Advertisement {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 150)
    private String title;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String description;

    @Column(nullable = false, length = 1000)
    private String posterUrl;

    @Column(length = 1000)
    private String socialThumbnailUrl;

    @Column(length = 40)
    @Builder.Default
    private String socialPlatform = "YOUTUBE"; // YOUTUBE, FACEBOOK, TIKTOK, OTHER

    @Column(columnDefinition = "TEXT")
    private String socialDescription;

    @Column(nullable = false, length = 1000)
    private String videoUrl;

    @Column(nullable = false)
    @Builder.Default
    private boolean active = true;

    @Column(nullable = false)
    @Builder.Default
    private int displayOrder = 0;

    @Column(nullable = false, updatable = false)
    @Builder.Default
    private Instant createdAt = Instant.now();

    @Column(nullable = false)
    @Builder.Default
    private Instant updatedAt = Instant.now();

    @PreUpdate
    public void onUpdate() {
        this.updatedAt = Instant.now();
    }
}