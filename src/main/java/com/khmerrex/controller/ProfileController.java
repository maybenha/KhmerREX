package com.khmerrex.controller;

import java.io.IOException;
import java.net.MalformedURLException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.UUID;

import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import com.khmerrex.dto.ProfileDtos.ProfileResponse;
import com.khmerrex.dto.ProfileDtos.UpdateProfileRequest;
import com.khmerrex.entity.User;
import com.khmerrex.entity.UserProfile;
import com.khmerrex.exception.ApiException;
import com.khmerrex.repository.UserProfileRepository;
import com.khmerrex.repository.UserRepository;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/profile")
@RequiredArgsConstructor
public class ProfileController {

    private final UserRepository userRepository;
    private final UserProfileRepository profileRepository;
    private static final Path UPLOAD_PATH = Paths.get("uploads").toAbsolutePath().normalize();

    @GetMapping
    public ResponseEntity<ProfileResponse> getProfile(Authentication auth) {
        User user = userRepository.findByUsername(auth.getName())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "User not found"));
        return ResponseEntity.ok(mapToResponse(user));
    }

    @PutMapping
    public ResponseEntity<ProfileResponse> updateProfile(Authentication auth,
                                                         @RequestBody UpdateProfileRequest req) {
        User user = userRepository.findByUsername(auth.getName())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "User not found"));

        if (req.getFullName() != null && !req.getFullName().isBlank()) {
            user.setFullName(req.getFullName().trim());
        }
        if (req.getEmail() != null) {
            String email = req.getEmail().trim();
            user.setEmail(email.isEmpty() ? null : email);
        }

        UserProfile profile = user.getProfile();
        if (profile == null) {
            profile = new UserProfile();
            profile.setUser(user);
            user.setProfile(profile);
        }

        // Save internet URL (or relative avatar path, or clear if empty string)
        if (req.getAvatarUrl() != null) {
            String url = req.getAvatarUrl().trim();
            if (url.isEmpty()) {
                profile.setAvatarUrl(null);
            } else {
                int idx = url.indexOf("/api/profile/avatars/");
                profile.setAvatarUrl(idx >= 0 ? url.substring(idx) : url);
            }
        }

        if (req.getGender() != null) profile.setGender(req.getGender().trim());
        if (req.getPlaceOfBirth() != null) profile.setPlaceOfBirth(req.getPlaceOfBirth().trim());
        if (req.getDateOfBirth() != null) profile.setDateOfBirth(req.getDateOfBirth());
        if (req.getOccupation() != null) profile.setOccupation(req.getOccupation().trim());
        if (req.getIdentityCardNumber() != null) profile.setIdentityCardNumber(req.getIdentityCardNumber().trim());
        if (req.getNationality() != null) profile.setNationality(req.getNationality().trim());
        if (req.getAddress() != null) profile.setAddress(req.getAddress().trim());
        if (req.getTelegramUsername() != null) profile.setTelegramUsername(req.getTelegramUsername().trim());
        if (req.getFacebookUsername() != null) profile.setFacebookUsername(req.getFacebookUsername().trim());
        if (req.getInstagramUsername() != null) profile.setInstagramUsername(req.getInstagramUsername().trim());

        profileRepository.save(profile);
        userRepository.save(user);

        return ResponseEntity.ok(mapToResponse(user));
    }

    @PostMapping(value = "/avatar", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ProfileResponse> uploadAvatar(Authentication auth,
                                                        @RequestParam("file") MultipartFile file) throws IOException {
        if (file == null || file.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Please select an image file");
        }

        User user = userRepository.findByUsername(auth.getName())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "User not found"));

        if (!Files.exists(UPLOAD_PATH)) Files.createDirectories(UPLOAD_PATH);

        String originalName = file.getOriginalFilename() != null ? file.getOriginalFilename() : "avatar.jpg";
        String safeName = Paths.get(originalName).getFileName().toString().replaceAll("[^a-zA-Z0-9._-]", "_");
        String filename = UUID.randomUUID() + "_" + safeName;

        Path filePath = UPLOAD_PATH.resolve(filename).normalize();
        Files.copy(file.getInputStream(), filePath, StandardCopyOption.REPLACE_EXISTING);

        UserProfile profile = user.getProfile();
        if (profile == null) {
            profile = new UserProfile();
            profile.setUser(user);
            user.setProfile(profile);
        }

        profile.setAvatarUrl("/api/profile/avatars/" + filename);
        profileRepository.save(profile);

        return ResponseEntity.ok(mapToResponse(user));
    }

    @GetMapping("/avatars/{filename:.+}")
    public ResponseEntity<Resource> serveAvatar(@PathVariable String filename) {
        if (filename == null || filename.contains("..")) {
            return ResponseEntity.badRequest().build();
        }
        try {
            Path filePath = UPLOAD_PATH.resolve(filename).normalize();
            if (!filePath.startsWith(UPLOAD_PATH) || !Files.exists(filePath)) {
                return ResponseEntity.notFound().build();
            }
            Resource resource = new UrlResource(filePath.toUri());
            String contentType = Files.probeContentType(filePath);
            MediaType mediaType = contentType != null ? MediaType.parseMediaType(contentType) : MediaType.IMAGE_JPEG;
            return ResponseEntity.ok().contentType(mediaType).body(resource);
        } catch (MalformedURLException e) {
            return ResponseEntity.notFound().build();
        } catch (IOException e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    private String currentBaseUrl() {
        return ServletUriComponentsBuilder.fromCurrentContextPath().build().toUriString();
    }

    private ProfileResponse mapToResponse(User user) {
        ProfileResponse res = new ProfileResponse();
        res.setFullName(user.getFullName());
        res.setUsername(user.getUsername());
        res.setEmail(user.getEmail());
        res.setPhoneNumber(user.getPhoneNumber());

        UserProfile p = user.getProfile();
        if (p != null) {
            String avatar = p.getAvatarUrl();
            if (avatar != null) {
                if (avatar.contains("/uploads/")) {
                    // Migrate any old "/uploads/filename" URLs on the fly
                    String fname = avatar.substring(avatar.lastIndexOf("/uploads/") + "/uploads/".length());
                    avatar = currentBaseUrl() + "/api/profile/avatars/" + fname;
                } else if (avatar.startsWith("/")) {
                    avatar = currentBaseUrl() + avatar;
                }
            }
            res.setAvatarUrl(avatar);
            res.setGender(p.getGender());
            res.setPlaceOfBirth(p.getPlaceOfBirth());
            res.setDateOfBirth(p.getDateOfBirth());
            res.setOccupation(p.getOccupation());
            res.setIdentityCardNumber(p.getIdentityCardNumber());
            res.setNationality(p.getNationality());
            res.setAddress(p.getAddress());
            res.setTelegramUsername(p.getTelegramUsername());
            res.setFacebookUsername(p.getFacebookUsername());
            res.setInstagramUsername(p.getInstagramUsername());
        }
        return res;
    }
}