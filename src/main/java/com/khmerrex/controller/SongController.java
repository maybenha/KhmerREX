package com.khmerrex.controller;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.khmerrex.entity.Song;
import com.khmerrex.repository.SongRepository;

@RestController
public class SongController {

    private final SongRepository songRepo;
    private final Path uploadDir = Paths.get("uploads", "songs").toAbsolutePath().normalize();

    public SongController(SongRepository songRepo) {
        this.songRepo = songRepo;
    }

    public record SongRequest(
            String title,
            String artist,
            String coverUrl,
            String audioUrl,
            Boolean active,
            Integer displayOrder
    ) {}

    // USER: Get active playlist
    @GetMapping("/api/songs")
    public List<Song> listActive() {
        return songRepo.findByActiveTrueOrderByDisplayOrderAscCreatedAtDesc();
    }

    // ADMIN: Get all songs
    @GetMapping("/api/admin/songs")
    public List<Song> listAllAdmin() {
        return songRepo.findAllByOrderByDisplayOrderAscCreatedAtDesc();
    }

    // ADMIN: Create song
    @PostMapping("/api/admin/songs")
    public ResponseEntity<?> create(@RequestBody SongRequest req) {
        if (req.title() == null || req.title().isBlank()
                || req.artist() == null || req.artist().isBlank()
                || req.audioUrl() == null || req.audioUrl().isBlank()) {
            return ResponseEntity.badRequest()
                    .body(Map.of("error", "Title, artist, and MP3 audio URL are required"));
        }

        Song s = new Song();
        s.setTitle(req.title().trim());
        s.setArtist(req.artist().trim());
        s.setCoverUrl(req.coverUrl() != null ? req.coverUrl().trim() : null);
        s.setAudioUrl(req.audioUrl().trim());
        s.setActive(req.active() == null || req.active());
        s.setDisplayOrder(req.displayOrder() != null ? req.displayOrder() : 0);
        s.setCreatedAt(Instant.now());
        s.setUpdatedAt(Instant.now());

        return ResponseEntity.status(HttpStatus.CREATED).body(songRepo.save(s));
    }

    // ADMIN: Update song
    @PutMapping("/api/admin/songs/{id}")
    public ResponseEntity<?> update(@PathVariable Long id, @RequestBody SongRequest req) {
        Optional<Song> opt = songRepo.findById(id);
        if (opt.isEmpty()) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(Map.of("error", "Song not found"));
        }

        Song s = opt.get();
        if (req.title() != null && !req.title().isBlank()) s.setTitle(req.title().trim());
        if (req.artist() != null && !req.artist().isBlank()) s.setArtist(req.artist().trim());
        if (req.coverUrl() != null) s.setCoverUrl(req.coverUrl().trim());
        if (req.audioUrl() != null && !req.audioUrl().isBlank()) s.setAudioUrl(req.audioUrl().trim());
        if (req.active() != null) s.setActive(req.active());
        if (req.displayOrder() != null) s.setDisplayOrder(req.displayOrder());
        s.setUpdatedAt(Instant.now());

        return ResponseEntity.ok(songRepo.save(s));
    }

    // ADMIN: Delete song
    @DeleteMapping("/api/admin/songs/{id}")
    public ResponseEntity<?> delete(@PathVariable Long id) {
        if (!songRepo.existsById(id)) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(Map.of("error", "Song not found"));
        }
        songRepo.deleteById(id);
        return ResponseEntity.ok(Map.of("deleted", true));
    }

    // ADMIN: Upload cover image
    @PostMapping("/api/admin/songs/upload-image")
    public ResponseEntity<?> uploadImage(@RequestParam("file") MultipartFile file) throws IOException {
        return saveUploadedFile(file, "img");
    }

    // ADMIN: Upload MP3 audio
    @PostMapping("/api/admin/songs/upload-audio")
    public ResponseEntity<?> uploadAudio(@RequestParam("file") MultipartFile file) throws IOException {
        return saveUploadedFile(file, "audio");
    }

    private ResponseEntity<?> saveUploadedFile(MultipartFile file, String prefix) throws IOException {
        if (file == null || file.isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("error", "File is empty"));
        }
        Files.createDirectories(uploadDir);

        String original = file.getOriginalFilename() != null ? file.getOriginalFilename() : "file";
        String ext = "";
        int dot = original.lastIndexOf('.');
        if (dot >= 0) ext = original.substring(dot).toLowerCase();

        String filename = prefix + "_" + UUID.randomUUID() + ext;
        Path target = uploadDir.resolve(filename).normalize();
        Files.copy(file.getInputStream(), target, StandardCopyOption.REPLACE_EXISTING);

        return ResponseEntity.ok(Map.of("url", "/api/songs/media/" + filename));
    }

    // PUBLIC: Stream uploaded MP3 or image
    @GetMapping("/api/songs/media/{filename:.+}")
    public ResponseEntity<Resource> serveMedia(@PathVariable String filename) throws IOException {
        Path filePath = uploadDir.resolve(filename).normalize();
        if (!filePath.startsWith(uploadDir) || !Files.exists(filePath)) {
            return ResponseEntity.notFound().build();
        }

        Resource resource = new UrlResource(filePath.toUri());
        String lower = filename.toLowerCase();
        MediaType mediaType = MediaType.APPLICATION_OCTET_STREAM;
        if (lower.endsWith(".mp3")) {
            mediaType = MediaType.valueOf("audio/mpeg");
        } else if (lower.endsWith(".m4a")) {
            mediaType = MediaType.valueOf("audio/mp4");
        } else if (lower.endsWith(".wav")) {
            mediaType = MediaType.valueOf("audio/wav");
        } else if (lower.endsWith(".png")) {
            mediaType = MediaType.IMAGE_PNG;
        } else if (lower.endsWith(".jpg") || lower.endsWith(".jpeg")) {
            mediaType = MediaType.IMAGE_JPEG;
        } else if (lower.endsWith(".webp")) {
            mediaType = MediaType.valueOf("image/webp");
        }

        return ResponseEntity.ok()
                .contentType(mediaType)
                .header(HttpHeaders.ACCEPT_RANGES, "bytes")
                .body(resource);
    }
}