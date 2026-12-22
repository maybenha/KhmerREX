package com.khmerrex.controller;

import com.khmerrex.dto.SyncDtos.*;
import com.khmerrex.service.SyncService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/sync")
@RequiredArgsConstructor
public class SyncController {

    private final SyncService syncService;

    @PostMapping("/transactions")
    public SyncBatchResponse push(Authentication auth,
                                  @Valid @RequestBody SyncBatchRequest req) {
        return syncService.acceptBatch(auth.getName(), req);
    }

    @GetMapping("/changes")
    public SyncChangesResponse changes(Authentication auth) {
        return syncService.changes(auth.getName());
    }
}