package com.khmerrex.controller;

import com.khmerrex.dto.TransactionDtos.*;
import com.khmerrex.service.TransactionService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/transactions")
@RequiredArgsConstructor
public class TransactionController {

    private final TransactionService txService;

    @GetMapping
    public List<TransactionResponse> list(Authentication auth) {
        return txService.listMine(auth.getName());
    }

    @GetMapping("/{id}")
    public TransactionResponse get(Authentication auth, @PathVariable Long id) {
        return txService.getOne(auth.getName(), id);
    }

    @PostMapping
    public TransactionResponse create(Authentication auth,
                                      @Valid @RequestBody CreateTransactionRequest req) {
        return txService.createSingle(auth.getName(), req);
    }

    @PostMapping("/income")
    public TransactionResponse income(Authentication auth,
                                      @Valid @RequestBody CreateTransactionRequest req) {
        req.setType("INCOME"); // Set type AFTER validation passes
        return txService.createSingle(auth.getName(), req);
    }

    @PostMapping("/expenses")
    public TransactionResponse expense(Authentication auth,
                                       @Valid @RequestBody CreateTransactionRequest req) {
        req.setType("EXPENSE");
        return txService.createSingle(auth.getName(), req);
    }

    @PostMapping("/transfers")
    public TransactionResponse transfer(Authentication auth,
                                        @Valid @RequestBody TransferRequest req) {
        return txService.transfer(auth.getName(), req);
    }
}