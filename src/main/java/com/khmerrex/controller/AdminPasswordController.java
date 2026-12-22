package com.khmerrex.controller;

import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.khmerrex.dto.AdminResetPasswordRequest;
import com.khmerrex.entity.User;
import com.khmerrex.exception.ApiException;
import com.khmerrex.repository.UserRepository;
import com.khmerrex.service.AdminService;
import com.khmerrex.service.NotificationService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
public class AdminPasswordController {

    private final UserRepository userRepo;
    private final PasswordEncoder passwordEncoder;
    private final AdminService adminService;
    private final NotificationService notificationService;

    @PostMapping("/users/{userId}/reset-password")
    @Transactional
    public ResponseEntity<?> resetUserPassword(
            Authentication auth,
            @PathVariable Long userId,
            @Valid @RequestBody AdminResetPasswordRequest req) {

        User user = userRepo.findById(userId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "User not found"));

        if (!req.getNewPassword().equals(req.getConfirmPassword())) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "New password and confirm password do not match");
        }

        // Optional phone number verification: if provided, it must match user's registered phone
        if (req.getPhoneNumber() != null && !req.getPhoneNumber().isBlank()) {
            String inputPhone = normalizePhone(req.getPhoneNumber());
            String userPhone = normalizePhone(user.getPhoneNumber());
            if (!inputPhone.equals(userPhone)) {
                throw new ApiException(HttpStatus.BAD_REQUEST,
                        "Phone number verification failed: does not match user's registered phone");
            }
        }

        user.setPassword(passwordEncoder.encode(req.getNewPassword()));
        user.setFailedAttempts(0);
        user.setLockUntil(null);
        userRepo.save(user);

        String adminName = (auth != null && auth.getName() != null) ? auth.getName() : "admin";
        adminService.log(adminName, "ADMIN_RESET_PASSWORD",
                "Reset password for user=" + user.getUsername());

        try {
            notificationService.push(
                    user,
                    "SECURITY",
                    "Password Reset by Admin",
                    "Your account password was reset by an administrator. You can now sign in with your new password."
            );
        } catch (Exception ignored) {}

        return ResponseEntity.ok(Map.of(
                "message", "Password reset successfully",
                "userId", user.getId(),
                "username", user.getUsername()
        ));
    }

    private String normalizePhone(String phone) {
        if (phone == null) return "";
        return phone.replaceAll("[\\s\\-()]", "").trim();
    }
}