package com.khmerrex.controller;

import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.khmerrex.entity.AdminUser;
import com.khmerrex.repository.AdminUserRepository;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

@RestController
@RequestMapping("/api/admin/auth")
public class AdminAuthController {

    private final AdminUserRepository adminUserRepository;
    private final AuthenticationManager adminAuthManager;
    private final SecurityContextRepository securityContextRepository;

    public AdminAuthController(
            AdminUserRepository adminUserRepository,
            @Qualifier("adminAuthManager") AuthenticationManager adminAuthManager,
            SecurityContextRepository securityContextRepository
    ) {
        this.adminUserRepository = adminUserRepository;
        this.adminAuthManager = adminAuthManager;
        this.securityContextRepository = securityContextRepository;
    }

    public record AdminLoginRequest(String username, String password) {}

    @PostMapping("/login")
    public ResponseEntity<?> login(
            @RequestBody AdminLoginRequest req,
            HttpServletRequest http,
            HttpServletResponse res
    ) {
        if (req == null || req.username() == null || req.password() == null) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(Map.of("error", "Username and password are required"));
        }

        String username = req.username().trim();
        try {
            var token = new UsernamePasswordAuthenticationToken(username, req.password());
            var auth = adminAuthManager.authenticate(token);

            // Invalidate any previous session (e.g. a regular user session)
            HttpSession old = http.getSession(false);
            if (old != null) old.invalidate();
            SecurityContextHolder.clearContext();

            SecurityContext context = SecurityContextHolder.createEmptyContext();
            context.setAuthentication(auth);
            SecurityContextHolder.setContext(context);

            http.getSession(true);
            securityContextRepository.saveContext(context, http, res);

            AdminUser admin = adminUserRepository.findByUsername(username).orElseThrow();

            Map<String, Object> body = new LinkedHashMap<>();
            body.put("authenticated", true);
            body.put("adminId", admin.getId());
            body.put("userId", admin.getId());
            body.put("username", admin.getUsername());
            body.put("fullName", admin.getFullName() == null ? "" : admin.getFullName());
            body.put("role", "ADMIN");
            body.put("status", "ACTIVE");
            return ResponseEntity.ok(body);

        } catch (AuthenticationException ex) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("error", "Invalid admin credentials"));
        }
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(HttpServletRequest http) {
        HttpSession s = http.getSession(false);
        if (s != null) s.invalidate();
        SecurityContextHolder.clearContext();
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/me")
    public ResponseEntity<?> me(Authentication auth) {
        if (auth == null) return ResponseEntity.status(401).build();
        AdminUser admin = adminUserRepository.findByUsername(auth.getName()).orElse(null);
        if (admin == null) return ResponseEntity.status(401).build();

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("authenticated", true);
        body.put("adminId", admin.getId());
        body.put("userId", admin.getId());
        body.put("username", admin.getUsername());
        body.put("fullName", admin.getFullName() == null ? "" : admin.getFullName());
        body.put("role", "ADMIN");
        body.put("status", "ACTIVE");
        return ResponseEntity.ok(body);
    }
}