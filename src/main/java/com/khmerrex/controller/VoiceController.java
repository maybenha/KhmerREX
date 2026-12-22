package com.khmerrex.controller;

import com.khmerrex.service.KiriVoiceService;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.concurrent.TimeUnit;

@RestController
@RequestMapping("/api/voice")
@RequiredArgsConstructor
public class VoiceController {

    private final KiriVoiceService kiriVoiceService;

    @PostMapping("/speak")
    public ResponseEntity<byte[]> speak(Authentication auth, @RequestBody SpeakRequest req) throws Exception {
        byte[] mp3 = kiriVoiceService.synthesizeMp3(req.getText());
        return ResponseEntity.ok()
                .contentType(MediaType.valueOf("audio/mpeg"))
                .cacheControl(CacheControl.maxAge(30, TimeUnit.DAYS))
                .body(mp3);
    }

    @Data
    public static class SpeakRequest {
        @NotBlank
        private String text;
        private String lang = "km"; // kept for compatibility; Maly reads both Khmer & English
    }
}