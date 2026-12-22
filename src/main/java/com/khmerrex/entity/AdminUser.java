package com.khmerrex.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.Instant;

@Entity
@Table(name = "admin_users")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class AdminUser {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 50)
    private String username;

    @Column(nullable = false, length = 100)
    private String password;

    @Column(nullable = false, length = 100)
    private String fullName;

    @Column(nullable = false, length = 20)
    @Builder.Default // <--- ADD THIS
    private String role = "ADMIN";

    @Column(nullable = false)
    @Builder.Default // <--- ADD THIS
    private boolean enabled = true;

    @Column(nullable = false, updatable = false)
    @Builder.Default // <--- ADD THIS
    private Instant createdAt = Instant.now();
}