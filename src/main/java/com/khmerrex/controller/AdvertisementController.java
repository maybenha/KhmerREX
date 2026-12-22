package com.khmerrex.controller;

import com.khmerrex.dto.AdDtos.*;
import com.khmerrex.service.AdvertisementService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.http.*;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.util.List;
import java.util.Map;

@RestController
@RequiredArgsConstructor
public class AdvertisementController {

    private final AdvertisementService adService;

    // ---------- USER ENDPOINTS ----------
    @GetMapping("/api/ads")
    public List<AdView> activeAds() {
        return adService.activeAds();
    }

    @GetMapping("/api/ads/media/{filename:.+}")
    public ResponseEntity<Resource> getMedia(@PathVariable String filename) throws IOException {
        Resource resource = adService.loadImage(filename);
        String contentType = Files.probeContentType(resource.getFile().toPath());
        if (contentType == null) contentType = MediaType.IMAGE_JPEG_VALUE;
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(contentType))
                .cacheControl(CacheControl.noCache())
                .body(resource);
    }

    // ---------- ADMIN ENDPOINTS ----------
    @GetMapping("/api/admin/ads")
    public List<AdView> allAds() {
        return adService.allAds();
    }

    @PostMapping("/api/admin/ads")
    public AdView create(Authentication auth, @Valid @RequestBody SaveAdRequest req) {
        return adService.create(auth.getName(), req);
    }

    @PutMapping("/api/admin/ads/{id}")
    public AdView update(Authentication auth, @PathVariable Long id, @Valid @RequestBody SaveAdRequest req) {
        return adService.update(auth.getName(), id, req);
    }

    @DeleteMapping("/api/admin/ads/{id}")
    public ResponseEntity<Void> delete(Authentication auth, @PathVariable Long id) {
        adService.delete(auth.getName(), id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping(value = "/api/admin/ads/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Map<String, String> uploadImage(@RequestParam("file") MultipartFile file) {
        String url = adService.storeImage(file);
        return Map.of("url", url);
    }
}