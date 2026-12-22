package com.khmerrex.service;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.HexFormat;
import java.util.Locale;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class KiriVoiceService {

    @Value("${kiri.tts.url:https://api.kiritts.com/v1/audio/speech}")
    private String apiUrl;

    @Value("${kiri.tts.api-key:}")
    private String apiKey;

    @Value("${kiri.tts.model:kiritts}")
    private String model;

    @Value("${kiri.tts.voice:Maly}")
    private String voice;

    @Value("${kiri.tts.speed:1.0}")
    private double speed;

    @Value("${kiri.tts.cache-dir:./voice-cache}")
    private String cacheDir;

    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .build();

    public byte[] synthesizeMp3(String text) throws IOException, InterruptedException {
        if (text == null || text.isBlank()) {
            throw new IllegalArgumentException("Text must not be blank");
        }
        String cleanText = text.trim();
        if (cleanText.length() > 500) {
            cleanText = cleanText.substring(0, 500);
        }

        // 1. Return cached MP3 if already generated
        String hash = sha256(model + "|" + voice + "|" + speed + "|" + cleanText);
        Path cacheFolder = Path.of(cacheDir);
        Files.createDirectories(cacheFolder);
        Path cachedFile = cacheFolder.resolve(hash + ".mp3");

        if (Files.exists(cachedFile) && Files.size(cachedFile) > 0) {
            return Files.readAllBytes(cachedFile);
        }

        if (apiKey == null || apiKey.isBlank()) {
            throw new IllegalStateException("KIRI_API_KEY is not configured on the server");
        }

        // 2. Build JSON payload safely without Jackson
        String jsonBody = String.format(
                Locale.US,
                "{\"model\":\"%s\",\"input\":\"%s\",\"voice\":\"%s\",\"response_format\":\"mp3\",\"speed\":%.2f}",
                escapeJson(model),
                escapeJson(cleanText),
                escapeJson(voice),
                speed
        );

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(apiUrl))
                .timeout(Duration.ofSeconds(25))
                .header("Authorization", "Bearer " + apiKey.trim())
                .header("Content-Type", "application/json; charset=utf-8")
                .POST(HttpRequest.BodyPublishers.ofString(jsonBody, StandardCharsets.UTF_8))
                .build();

        HttpResponse<byte[]> response = httpClient.send(request, HttpResponse.BodyHandlers.ofByteArray());

        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            String err = new String(response.body(), StandardCharsets.UTF_8);
            throw new IllegalStateException("Kiri TTS failed (" + response.statusCode() + "): " + err);
        }

        byte[] mp3Bytes = response.body();
        Files.write(cachedFile, mp3Bytes);
        return mp3Bytes;
    }

    private String escapeJson(String s) {
        StringBuilder sb = new StringBuilder(s.length() + 16);
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '"' -> sb.append("\\\"");
                case '\\' -> sb.append("\\\\");
                case '\b' -> sb.append("\\b");
                case '\f' -> sb.append("\\f");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\t' -> sb.append("\\t");
                default -> {
                    if (c < 0x20) {
                        sb.append(String.format("\\u%04x", (int) c));
                    } else {
                        sb.append(c);
                    }
                }
            }
        }
        return sb.toString();
    }

    private String sha256(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(md.digest(input.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }
}