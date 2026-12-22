package com.khmerrex.controller;

import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.khmerrex.dto.AuthResponse;
import com.khmerrex.dto.ChangePasswordRequest;
import com.khmerrex.dto.LoginRequest;
import com.khmerrex.dto.PasswordStatusResponse;
import com.khmerrex.dto.RegisterRequest;
import com.khmerrex.entity.User;
import com.khmerrex.repository.UserRepository;
import com.khmerrex.service.AuthService;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;
    private final UserRepository userRepository;

    @PostMapping("/register")
    public ResponseEntity<AuthResponse> register(@Valid @RequestBody RegisterRequest req) {
        return ResponseEntity.ok(authService.register(req));
    }

    @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(@Valid @RequestBody LoginRequest req,
                                              HttpServletRequest http) {
        return ResponseEntity.ok(authService.login(req, http));
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(HttpServletRequest http) {
        authService.logout(http);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/me")
    public ResponseEntity<?> me(Authentication auth) {
        if (auth == null) return ResponseEntity.status(401).build();

        User user = userRepository.findByUsername(auth.getName()).orElse(null);
        if (user == null) return ResponseEntity.status(401).build();

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("authenticated", true);
        body.put("userId", user.getId());
        body.put("username", user.getUsername());
        body.put("fullName", user.getFullName() == null ? "" : user.getFullName());
        body.put("role", "USER");
        body.put("status", user.getStatus());
        return ResponseEntity.ok(body);
    }

    @GetMapping("/password-status")
    public ResponseEntity<PasswordStatusResponse> passwordStatus(Authentication auth) {
        if (auth == null) return ResponseEntity.status(401).build();
        return ResponseEntity.ok(authService.getPasswordStatus(auth.getName()));
    }

    @PostMapping("/change-password")
    public ResponseEntity<PasswordStatusResponse> changePassword(
            Authentication auth,
            @Valid @RequestBody ChangePasswordRequest req) {
        if (auth == null) return ResponseEntity.status(401).build();
        return ResponseEntity.ok(authService.changePassword(auth.getName(), req));
    }
}