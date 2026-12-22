package com.khmerrex.controller;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.khmerrex.dto.FinancialReportDtos.ReportResponse;
import com.khmerrex.dto.FinancialReportDtos.SaveReportRequest;
import com.khmerrex.service.FinancialReportService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/reports")
@RequiredArgsConstructor
public class FinancialReportController {

    private final FinancialReportService svc;

    @GetMapping
    public List<ReportResponse> list(Authentication auth) {
        return svc.listMine(auth.getName());
    }

    @PostMapping
    public ReportResponse save(Authentication auth, @Valid @RequestBody SaveReportRequest req) {
        return svc.save(auth.getName(), req);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(Authentication auth, @PathVariable Long id) {
        svc.delete(auth.getName(), id);
        return ResponseEntity.noContent().build();
    }
}