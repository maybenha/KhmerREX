package com.khmerrex.controller;

import java.time.LocalDate;
import java.util.List;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.khmerrex.dto.BudgetDtos.BudgetHistoryItem;
import com.khmerrex.dto.BudgetDtos.BudgetResponse;
import com.khmerrex.dto.BudgetDtos.CreateBudgetRequest;
import com.khmerrex.dto.BudgetDtos.UpdateBudgetRequest;
import com.khmerrex.service.BudgetService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/budgets")
@RequiredArgsConstructor
public class BudgetController {

    private final BudgetService svc;

    @GetMapping
    public List<BudgetResponse> list(Authentication auth) {
        return svc.list(auth.getName());
    }

    @PostMapping
    public BudgetResponse create(Authentication auth, @Valid @RequestBody CreateBudgetRequest req) {
        return svc.create(auth.getName(), req);
    }

    @PutMapping("/{id}")
    public BudgetResponse update(Authentication auth, @PathVariable Long id,
                                 @RequestBody UpdateBudgetRequest req) {
        return svc.update(auth.getName(), id, req);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(Authentication auth, @PathVariable Long id) {
        svc.delete(auth.getName(), id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/history")
    public List<BudgetHistoryItem> history(
            Authentication auth,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return svc.history(auth.getName(), from, to);
    }
}