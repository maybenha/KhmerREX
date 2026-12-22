package com.khmerrex.controller;

import com.khmerrex.dto.GoalDtos.*;
import com.khmerrex.service.GoalService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/goals")
@RequiredArgsConstructor
public class GoalController {

    private final GoalService svc;

    @GetMapping
    public List<GoalResponse> list(Authentication auth) {
        return svc.list(auth.getName());
    }

    @PostMapping
    public GoalResponse create(Authentication auth, @Valid @RequestBody CreateGoalRequest req) {
        return svc.create(auth.getName(), req);
    }

    @PostMapping("/{id}/contribute")
    public GoalResponse contribute(Authentication auth, @PathVariable Long id,
                                   @Valid @RequestBody ContributeRequest req) {
        return svc.contribute(auth.getName(), id, req);
    }

    @PostMapping("/{id}/return-to-wallet")
    public GoalResponse returnToWallet(Authentication auth, @PathVariable Long id) {
        return svc.returnToWallet(auth.getName(), id);
    }

    @PatchMapping("/{id}/cancel")
    public ResponseEntity<Void> cancel(Authentication auth, @PathVariable Long id) {
        svc.cancel(auth.getName(), id);
        return ResponseEntity.noContent().build();
    }
}