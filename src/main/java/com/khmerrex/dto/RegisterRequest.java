package com.khmerrex.dto;

import jakarta.validation.constraints.*;
import lombok.*;

@Getter
@Setter
public class RegisterRequest {
    @NotBlank private String fullName;
    @NotBlank @Size(min = 3, max = 50) private String username;
    @Email private String email;
    @NotBlank private String phoneNumber;
    @NotBlank @Size(min = 8, max = 100) private String password;
    @NotBlank private String confirmPassword;
    @AssertTrue(message = "You must accept the terms") private boolean acceptedTerms;
}