package com.khmerrex.service;

import com.khmerrex.dto.AdDtos.*;
import com.khmerrex.entity.ActivityLog;
import com.khmerrex.entity.Advertisement;
import com.khmerrex.exception.ApiException;
import com.khmerrex.repository.ActivityLogRepository;
import com.khmerrex.repository.AdvertisementRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.*;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class AdvertisementService {

    private final AdvertisementRepository adRepo;
    private final ActivityLogRepository logRepo;

    @Value("${khmerrex.upload.ads-dir:uploads/ads}")
    private String uploadDir;

    private static final Set<String> ALLOWED_EXT = Set.of("png", "jpg", "jpeg", "webp", "gif");

    @Transactional(readOnly = true)
    public List<AdView> activeAds() {
        return adRepo.findByActiveTrueOrderByDisplayOrderAscCreatedAtDesc()
                .stream().map(this::toView).toList();
    }

    @Transactional(readOnly = true)
    public List<AdView> allAds() {
        return adRepo.findAllByOrderByDisplayOrderAscCreatedAtDesc()
                .stream().map(this::toView).toList();
    }

    @Transactional
    public AdView create(String adminName, SaveAdRequest req) {
        Advertisement ad = Advertisement.builder()
                .title(req.getTitle().trim())
                .description(req.getDescription().trim())
                .posterUrl(req.getPosterUrl().trim())
                .socialThumbnailUrl(trimOrNull(req.getSocialThumbnailUrl()))
                .socialPlatform(normalizePlatform(req.getSocialPlatform()))
                .socialDescription(trimOrNull(req.getSocialDescription()))
                .videoUrl(req.getVideoUrl().trim())
                .active(req.getActive() == null || req.getActive())
                .displayOrder(req.getDisplayOrder() == null ? 0 : req.getDisplayOrder())
                .build();
        ad = adRepo.save(ad);
        logAdmin(adminName, "AD_CREATED", "id=" + ad.getId() + " title=" + ad.getTitle());
        return toView(ad);
    }

    @Transactional
    public AdView update(String adminName, Long id, SaveAdRequest req) {
        Advertisement ad = adRepo.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Advertisement not found"));

        ad.setTitle(req.getTitle().trim());
        ad.setDescription(req.getDescription().trim());
        ad.setPosterUrl(req.getPosterUrl().trim());
        ad.setSocialThumbnailUrl(trimOrNull(req.getSocialThumbnailUrl()));
        ad.setSocialPlatform(normalizePlatform(req.getSocialPlatform()));
        ad.setSocialDescription(trimOrNull(req.getSocialDescription()));
        ad.setVideoUrl(req.getVideoUrl().trim());
        if (req.getActive() != null) ad.setActive(req.getActive());
        if (req.getDisplayOrder() != null) ad.setDisplayOrder(req.getDisplayOrder());

        ad = adRepo.save(ad);
        logAdmin(adminName, "AD_UPDATED", "id=" + ad.getId() + " title=" + ad.getTitle());
        return toView(ad);
    }

    @Transactional
    public void delete(String adminName, Long id) {
        Advertisement ad = adRepo.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Advertisement not found"));
        adRepo.delete(ad);
        logAdmin(adminName, "AD_DELETED", "id=" + id + " title=" + ad.getTitle());
    }

    public String storeImage(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Image file is required");
        }
        String original = file.getOriginalFilename() == null ? "image.jpg" : file.getOriginalFilename();
        String ext = "";
        int dot = original.lastIndexOf('.');
        if (dot >= 0 && dot < original.length() - 1) {
            ext = original.substring(dot + 1).toLowerCase();
        }
        if (!ALLOWED_EXT.contains(ext)) {
            ext = "jpg";
        }

        String filename = UUID.randomUUID() + "." + ext;
        try {
            Path dir = Paths.get(uploadDir).toAbsolutePath().normalize();
            Files.createDirectories(dir);
            Path target = dir.resolve(filename).normalize();
            if (!target.startsWith(dir)) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid file path");
            }
            Files.copy(file.getInputStream(), target, StandardCopyOption.REPLACE_EXISTING);
            return "/api/ads/media/" + filename;
        } catch (IOException e) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to store image: " + e.getMessage());
        }
    }

    public Resource loadImage(String filename) {
        try {
            Path dir = Paths.get(uploadDir).toAbsolutePath().normalize();
            Path file = dir.resolve(filename).normalize();
            if (!file.startsWith(dir) || !Files.exists(file)) {
                throw new ApiException(HttpStatus.NOT_FOUND, "Image not found");
            }
            return new UrlResource(file.toUri());
        } catch (IOException e) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Image not found");
        }
    }

    private String normalizePlatform(String p) {
        if (p == null || p.isBlank()) return "YOUTUBE";
        return p.trim().toUpperCase();
    }

    private String trimOrNull(String s) {
        return (s == null || s.isBlank()) ? null : s.trim();
    }

    private void logAdmin(String adminName, String action, String detail) {
        logRepo.save(ActivityLog.builder()
                .actorType("ADMIN")
                .actorName(adminName)
                .action(action)
                .detail(detail)
                .build());
    }

    private AdView toView(Advertisement a) {
        return AdView.builder()
                .id(a.getId())
                .title(a.getTitle())
                .description(a.getDescription())
                .posterUrl(a.getPosterUrl())
                .socialThumbnailUrl(a.getSocialThumbnailUrl())
                .socialPlatform(a.getSocialPlatform())
                .socialDescription(a.getSocialDescription())
                .videoUrl(a.getVideoUrl())
                .active(a.isActive())
                .displayOrder(a.getDisplayOrder())
                .createdAt(a.getCreatedAt())
                .updatedAt(a.getUpdatedAt())
                .build();
    }
}