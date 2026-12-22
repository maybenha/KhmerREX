package com.khmerrex.service;

import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.khmerrex.dto.AuthResponse;
import com.khmerrex.dto.ChangePasswordRequest;
import com.khmerrex.dto.LoginRequest;
import com.khmerrex.dto.PasswordStatusResponse;
import com.khmerrex.dto.RegisterRequest;
import com.khmerrex.entity.User;
import com.khmerrex.entity.UserProfile;
import com.khmerrex.exception.ApiException;
import com.khmerrex.repository.UserProfileRepository;
import com.khmerrex.repository.UserRepository;
import com.khmerrex.security.CustomUserDetailsService;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

@Service
public class AuthService {

    private static final long PASSWORD_CHANGE_COOLDOWN_DAYS = 30L;

    private final UserRepository userRepository;
    private final UserProfileRepository profileRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final CustomUserDetailsService userDetailsService;
    private final NotificationService notificationService;

    public AuthService(
            UserRepository userRepository,
            UserProfileRepository profileRepository,
            PasswordEncoder passwordEncoder,
            @Qualifier("userAuthManager") AuthenticationManager authenticationManager,
            CustomUserDetailsService userDetailsService,
            NotificationService notificationService
    ) {
        this.userRepository = userRepository;
        this.profileRepository = profileRepository;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
        this.userDetailsService = userDetailsService;
        this.notificationService = notificationService;
    }

    @Value("${khmerrex.security.max-failed-attempts:3}")
    private int maxFailedAttempts;

    @Value("${khmerrex.security.lock-seconds:30}")
    private int lockSeconds;

    @Value("${khmerrex.security.suspend-after-attempts:10}")
    private int suspendAfter;

    @Transactional
    public AuthResponse register(RegisterRequest req) {
        if (!req.getPassword().equals(req.getConfirmPassword())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Passwords do not match");
        }
        if (!req.isAcceptedTerms()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "You must accept the terms");
        }
        if (userRepository.existsByUsername(req.getUsername())) {
            throw new ApiException(HttpStatus.CONFLICT, "Username already in use");
        }
        if (userRepository.existsByPhoneNumber(req.getPhoneNumber())) {
            throw new ApiException(HttpStatus.CONFLICT, "Phone number already in use");
        }

        User user = User.builder()
                .fullName(req.getFullName())
                .username(req.getUsername())
                .email(req.getEmail())
                .phoneNumber(req.getPhoneNumber())
                .password(passwordEncoder.encode(req.getPassword()))
                .status("ACTIVE")
                .enabled(true)
                .build();
        user = userRepository.save(user);

        UserProfile profile = UserProfile.builder().user(user).build();
        profileRepository.save(profile);

        return toResponse(user);
    }

    @Transactional(noRollbackFor = ApiException.class)
    public AuthResponse login(LoginRequest req, HttpServletRequest http) {
        String identifier = req.getUsernameOrPhone() == null ? "" : req.getUsernameOrPhone().trim();

        User user = userRepository.findByUsername(identifier)
                .or(() -> userRepository.findByPhoneNumber(identifier))
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Invalid username/phone or password"));

        if ("SUSPENDED".equalsIgnoreCase(user.getStatus()) || !user.isEnabled()) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Account suspended. Contact administrator.");
        }

        Instant now = Instant.now();
        if (user.getLockUntil() != null && user.getLockUntil().isAfter(now)) {
            long secondsLeft = Math.max(1L, Duration.between(now, user.getLockUntil()).getSeconds());
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS,
                    "Account temporarily locked. Try again in " + secondsLeft + " seconds.");
        }

        try {
            var token = new UsernamePasswordAuthenticationToken(user.getUsername(), req.getPassword());
            var auth = authenticationManager.authenticate(token);

            HttpSession old = http.getSession(false);
            if (old != null) old.invalidate();
            SecurityContextHolder.clearContext();

            SecurityContextHolder.getContext().setAuthentication(auth);
            HttpSession session = http.getSession(true);
            session.setAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY,
                    SecurityContextHolder.getContext());

            user.setFailedAttempts(0);
            user.setLockUntil(null);
            userRepository.save(user);
            return toResponse(user);
        } catch (BadCredentialsException ex) {
            int attempts = user.getFailedAttempts() + 1;
            user.setFailedAttempts(attempts);

            if (attempts >= suspendAfter) {
                user.setStatus("SUSPENDED");
                user.setEnabled(false);
            } else if (attempts >= maxFailedAttempts) {
                user.setLockUntil(Instant.now().plusSeconds(lockSeconds));
            }
            userRepository.save(user);

            throw new ApiException(HttpStatus.UNAUTHORIZED,
                    "Invalid username/phone or password. Attempts: " + attempts);
        }
    }

    public void logout(HttpServletRequest http) {
        HttpSession s = http.getSession(false);
        if (s != null) s.invalidate();
        SecurityContextHolder.clearContext();
    }

    @Transactional(readOnly = true)
    public PasswordStatusResponse getPasswordStatus(String username) {
        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "User not found"));

        Instant last = user.getLastPasswordChangedAt();
        if (last == null) {
            return PasswordStatusResponse.builder()
                    .canChange(true)
                    .lastChangedAt(null)
                    .nextAllowedAt(null)
                    .daysRemaining(0)
                    .build();
        }

        Instant now = Instant.now();
        Instant nextAllowed = last.plus(PASSWORD_CHANGE_COOLDOWN_DAYS, ChronoUnit.DAYS);
        if (!now.isBefore(nextAllowed)) {
            return PasswordStatusResponse.builder()
                    .canChange(true)
                    .lastChangedAt(last)
                    .nextAllowedAt(nextAllowed)
                    .daysRemaining(0)
                    .build();
        }

        long hoursLeft = Duration.between(now, nextAllowed).toHours();
        long daysLeft = Math.max(1L, (hoursLeft + 23L) / 24L);
        return PasswordStatusResponse.builder()
                .canChange(false)
                .lastChangedAt(last)
                .nextAllowedAt(nextAllowed)
                .daysRemaining(daysLeft)
                .build();
    }

    @Transactional
    public PasswordStatusResponse changePassword(String username, ChangePasswordRequest req) {
        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "User not found"));

        if (!req.getNewPassword().equals(req.getConfirmPassword())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "New password and confirm password do not match");
        }
        if (req.getNewPassword().trim().length() < 8) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "New password must be at least 8 characters");
        }
        if (!req.getNewPassword().equals(req.getConfirmPassword())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "New password and confirm password do not match");
        }
        if (!passwordEncoder.matches(req.getOldPassword(), user.getPassword())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Current password is incorrect");
        }
        if (req.getOldPassword().equals(req.getNewPassword())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "New password must be different from current password");
        }

        Instant now = Instant.now();
        Instant last = user.getLastPasswordChangedAt();
        if (last != null) {
            Instant nextAllowed = last.plus(PASSWORD_CHANGE_COOLDOWN_DAYS, ChronoUnit.DAYS);
            if (now.isBefore(nextAllowed)) {
                long hoursLeft = Duration.between(now, nextAllowed).toHours();
                long daysLeft = Math.max(1L, (hoursLeft + 23L) / 24L);
                throw new ApiException(
                        HttpStatus.TOO_MANY_REQUESTS,
                        "You can only change your password once every 30 days. " +
                        "Please wait " + daysLeft + " more day(s) or contact Admin for an urgent reset."
                );
            }
        }

        user.setPassword(passwordEncoder.encode(req.getNewPassword()));
        user.setLastPasswordChangedAt(now);
        userRepository.save(user);

        try {
            notificationService.push(
                    user,
                    "SECURITY",
                    "Password Changed",
                    "Your password was updated successfully. Next self-change is available in 30 days."
            );
        } catch (Exception ignored) {}

        return PasswordStatusResponse.builder()
                .canChange(false)
                .lastChangedAt(now)
                .nextAllowedAt(now.plus(PASSWORD_CHANGE_COOLDOWN_DAYS, ChronoUnit.DAYS))
                .daysRemaining(PASSWORD_CHANGE_COOLDOWN_DAYS)
                .build();
    }

    private AuthResponse toResponse(User u) {
        return AuthResponse.builder()
                .userId(u.getId())
                .username(u.getUsername())
                .fullName(u.getFullName())
                .role("USER")
                .status(u.getStatus())
                .build();
    }
}