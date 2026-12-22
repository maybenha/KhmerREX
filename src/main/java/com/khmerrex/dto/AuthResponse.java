package com.khmerrex.dto;

import lombok.*;

@Getter @Setter @Builder @AllArgsConstructor @NoArgsConstructor
public class AuthResponse {
    private Long userId;
    private String username;
    private String fullName;
    private String role;
    private String status;
}