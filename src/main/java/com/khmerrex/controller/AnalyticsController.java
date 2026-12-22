package com.khmerrex.controller;

import com.khmerrex.dto.AnalyticsDtos.*;
import com.khmerrex.service.AnalyticsService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/analytics")
@RequiredArgsConstructor
public class AnalyticsController {

    private final AnalyticsService svc;

    @GetMapping("/bundle")
    public AnalyticsBundle bundle(Authentication auth) { return svc.bundle(auth.getName()); }

    @GetMapping("/summary")
    public Summary summary(Authentication auth) { return svc.bundle(auth.getName()).getSummary(); }
}