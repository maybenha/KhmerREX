// package com.khmerrex.service;

// import com.khmerrex.dto.ProfileDtos.ProfileResponse;
// import com.khmerrex.dto.ProfileDtos.UpdateProfileRequest;
// import com.khmerrex.entity.User;
// import com.khmerrex.entity.UserProfile;
// import com.khmerrex.exception.ApiException;
// import com.khmerrex.repository.UserProfileRepository;
// import com.khmerrex.repository.UserRepository;
// import lombok.RequiredArgsConstructor;
// import org.springframework.core.io.Resource;
// import org.springframework.core.io.UrlResource;
// import org.springframework.http.HttpStatus;
// import org.springframework.stereotype.Service;
// import org.springframework.transaction.annotation.Transactional;
// import org.springframework.web.multipart.MultipartFile;

// import java.io.IOException;
// import java.net.MalformedURLException;
// import java.nio.file.Files;
// import java.nio.file.Path;
// import java.nio.file.Paths;
// import java.nio.file.StandardCopyOption;
// import java.util.UUID;

// @Service
// @RequiredArgsConstructor
// public class ProfileService {

//     private final UserRepository userRepository;
//     private final UserProfileRepository profileRepository;

//     private static final Path AVATAR_DIR = Paths.get("uploads", "avatars").toAbsolutePath().normalize();

//     @Transactional
//     public ProfileResponse getProfile(String username, String baseUrl) {
//         User user = requireUser(username);
//         UserProfile profile = getOrCreateProfile(user);
//         return toResponse(user, profile, baseUrl);
//     }

//     @Transactional
//     public ProfileResponse updateProfile(String username, UpdateProfileRequest req, String baseUrl) {
//         User user = requireUser(username);
//         UserProfile profile = getOrCreateProfile(user);

//         if (req.getFullName() != null && !req.getFullName().isBlank()) {
//             user.setFullName(req.getFullName().trim());
//         }
//         if (req.getEmail() != null) {
//             String email = req.getEmail().trim();
//             user.setEmail(email.isEmpty() ? null : email);
//         }
//         userRepository.save(user);

//         if (req.getAvatarUrl() != null) {
//             String url = req.getAvatarUrl().trim();
//             if (url.isEmpty()) {
//                 profile.setAvatarUrl(null);
//             } else {
//                 // Keep relative path clean if full local avatar URL was sent back
//                 int idx = url.indexOf("/api/profile/avatars/");
//                 profile.setAvatarUrl(idx >= 0 ? url.substring(idx) : url);
//             }
//         }
//         if (req.getGender() != null) profile.setGender(blankToNull(req.getGender()));
//         if (req.getPlaceOfBirth() != null) profile.setPlaceOfBirth(blankToNull(req.getPlaceOfBirth()));
//         if (req.getDateOfBirth() != null) profile.setDateOfBirth(req.getDateOfBirth());
//         if (req.getOccupation() != null) profile.setOccupation(blankToNull(req.getOccupation()));
//         if (req.getIdentityCardNumber() != null) profile.setIdentityCardNumber(blankToNull(req.getIdentityCardNumber()));
//         if (req.getNationality() != null) profile.setNationality(blankToNull(req.getNationality()));
//         if (req.getAddress() != null) profile.setAddress(blankToNull(req.getAddress()));
//         if (req.getTelegramUsername() != null) profile.setTelegramUsername(blankToNull(req.getTelegramUsername()));
//         if (req.getFacebookUsername() != null) profile.setFacebookUsername(blankToNull(req.getFacebookUsername()));
//         if (req.getInstagramUsername() != null) profile.setInstagramUsername(blankToNull(req.getInstagramUsername()));

//         profileRepository.save(profile);
//         return toResponse(user, profile, baseUrl);
//     }

//     @Transactional
//     public ProfileResponse uploadAvatar(String username, MultipartFile file, String baseUrl) {
//         if (file == null || file.isEmpty()) {
//             throw new ApiException(HttpStatus.BAD_REQUEST, "Please select an image file");
//         }

//         String contentType = file.getContentType();
//         if (contentType != null && !contentType.startsWith("image/")) {
//             throw new ApiException(HttpStatus.BAD_REQUEST, "Only image files are allowed");
//         }

//         User user = requireUser(username);
//         UserProfile profile = getOrCreateProfile(user);

//         String originalName = file.getOriginalFilename() != null ? file.getOriginalFilename() : "avatar.jpg";
//         String ext = ".jpg";
//         int dot = originalName.lastIndexOf('.');
//         if (dot >= 0 && dot < originalName.length() - 1) {
//             ext = originalName.substring(dot).toLowerCase();
//         }

//         String filename = "user_" + user.getId() + "_" + UUID.randomUUID().toString().substring(0, 8) + ext;

//         try {
//             Files.createDirectories(AVATAR_DIR);
//             Path target = AVATAR_DIR.resolve(filename).normalize();
//             if (!target.startsWith(AVATAR_DIR)) {
//                 throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid file path");
//             }
//             Files.copy(file.getInputStream(), target, StandardCopyOption.REPLACE_EXISTING);
//         } catch (IOException e) {
//             throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to save avatar image");
//         }

//         profile.setAvatarUrl("/api/profile/avatars/" + filename);
//         profileRepository.save(profile);
//         return toResponse(user, profile, baseUrl);
//     }

//     public Resource loadAvatar(String filename) {
//         if (filename == null || filename.contains("..")) {
//             throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid filename");
//         }
//         try {
//             Path filePath = AVATAR_DIR.resolve(filename).normalize();
//             if (!filePath.startsWith(AVATAR_DIR) || !Files.exists(filePath)) {
//                 throw new ApiException(HttpStatus.NOT_FOUND, "Avatar not found");
//             }
//             return new UrlResource(filePath.toUri());
//         } catch (MalformedURLException e) {
//             throw new ApiException(HttpStatus.NOT_FOUND, "Avatar not found");
//         }
//     }

//     public String detectContentType(String filename) {
//         try {
//             Path filePath = AVATAR_DIR.resolve(filename).normalize();
//             String type = Files.probeContentType(filePath);
//             return type != null ? type : "image/jpeg";
//         } catch (IOException e) {
//             return "image/jpeg";
//         }
//     }

//     private User requireUser(String username) {
//         return userRepository.findByUsername(username)
//                 .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "User not found"));
//     }

//     private UserProfile getOrCreateProfile(User user) {
//         return profileRepository.findByUserId(user.getId())
//                 .orElseGet(() -> profileRepository.save(UserProfile.builder().user(user).build()));
//     }

//     private String blankToNull(String val) {
//         String trimmed = val.trim();
//         return trimmed.isEmpty() ? null : trimmed;
//     }

//     private ProfileResponse toResponse(User u, UserProfile p, String baseUrl) {
//         String rawAvatar = p.getAvatarUrl();
//         String fullAvatar = rawAvatar;
//         if (rawAvatar != null && rawAvatar.startsWith("/") && baseUrl != null && !baseUrl.isBlank()) {
//             fullAvatar = baseUrl + rawAvatar;
//         }

//         ProfileResponse res = new ProfileResponse();
//         res.setFullName(u.getFullName());
//         res.setUsername(u.getUsername());
//         res.setEmail(u.getEmail());
//         res.setPhoneNumber(u.getPhoneNumber());
//         res.setAvatarUrl(fullAvatar);
//         res.setGender(p.getGender());
//         res.setPlaceOfBirth(p.getPlaceOfBirth());
//         res.setDateOfBirth(p.getDateOfBirth());
//         res.setOccupation(p.getOccupation());
//         res.setIdentityCardNumber(p.getIdentityCardNumber());
//         res.setNationality(p.getNationality());
//         res.setAddress(p.getAddress());
//         res.setTelegramUsername(p.getTelegramUsername());
//         res.setFacebookUsername(p.getFacebookUsername());
//         res.setInstagramUsername(p.getInstagramUsername());
//         return res;
//     }
// }