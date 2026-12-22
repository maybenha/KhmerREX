package com.khmerrex.dto;

import jakarta.validation.constraints.*;
import lombok.*;

@Getter
@Setter
public class LoginRequest {
    @NotBlank private String usernameOrPhone;
    @NotBlank private String password;
}