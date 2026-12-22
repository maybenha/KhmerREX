package com.khmerrex.controller;

import com.khmerrex.dto.AdminDtos.*;
import com.khmerrex.service.AdminService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
public class AdminController {

    private final AdminService svc;

    @GetMapping("/dashboard")
    public DashboardBundle dashboard() { return svc.dashboard(); }

    @GetMapping("/users")
    public List<AdminUserView> users() { return svc.users(); }

    @PatchMapping("/users/{id}/status")
    public AdminUserView setStatus(Authentication auth, @PathVariable Long id,
                                   @Valid @RequestBody UpdateUserStatusRequest req) {
        return svc.setStatus(auth.getName(), id, req.getStatus());
    }

    @GetMapping("/cards")
    public List<AdminCardView> cards() { return svc.cards(); }

    @GetMapping("/transactions")
    public List<AdminTxView> transactions() { return svc.transactions(); }

    @GetMapping("/activity-logs")
    public List<ActivityLogView> logs() { return svc.activityLogs(); }

    @GetMapping("/funding-requests")
    public List<FundingRequestView> funding() { return svc.fundingRequests(); }

    @PostMapping("/funding-requests/{id}/approve")
    public FundingRequestView approve(Authentication auth, @PathVariable Long id,
                                      @RequestParam(required = false) String note) {
        return svc.decide(auth.getName(), id, true, note);
    }

    @PostMapping("/funding-requests/{id}/reject")
    public FundingRequestView reject(Authentication auth, @PathVariable Long id,
                                     @RequestParam(required = false) String note) {
        return svc.decide(auth.getName(), id, false, note);
    }
}