package com.khmerrex.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.Instant;

@Entity
@Table(name = "activity_logs",
       indexes = @Index(name = "idx_act_created", columnList = "createdAt"))
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class ActivityLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 20)
    private String actorType;   // ADMIN, USER, SYSTEM

    @Column(nullable = false, length = 80)
    private String actorName;

    @Column(nullable = false, length = 80)
    private String action;

    @Column(length = 500)
    private String detail;

    @Column(length = 60)
    private String ipAddress;

    @Column(nullable = false, updatable = false)
    @Builder.Default
    private Instant createdAt = Instant.now();
}