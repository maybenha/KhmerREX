package com.khmerrex.dto;

import java.time.LocalDate;

import lombok.Data;

public class ProfileDtos {

    @Data
    public static class ProfileResponse {
        private String fullName;
        private String username;
        private String email;
        private String phoneNumber;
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

    @Data
    public static class UpdateProfileRequest {
        private String fullName;
        private String email;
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
}