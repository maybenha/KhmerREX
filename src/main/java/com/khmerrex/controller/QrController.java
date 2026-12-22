package com.khmerrex.controller;

import com.khmerrex.dto.QrDtos.*;
import com.khmerrex.dto.TransactionDtos.TransactionResponse;
import com.khmerrex.service.QrService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/qr")
@RequiredArgsConstructor
public class QrController {

    private final QrService qrService;

    @GetMapping("/wallets/{cardId}")
    public WalletQrPayload payload(Authentication auth, @PathVariable Long cardId) {
        return qrService.payloadFor(auth.getName(), cardId);
    }

    @GetMapping("/cards/{cardId}")
    public WalletQrInfo cardInfo(@PathVariable Long cardId) {
        return qrService.resolveByCardId(cardId);
    }

    @PostMapping("/resolve")
    public WalletQrInfo resolve(@Valid @RequestBody ResolveQrRequest req) {
        return qrService.resolve(req.getQrToken());
    }

    @PostMapping("/payments")
    public TransactionResponse pay(Authentication auth,
                                   @Valid @RequestBody QrPaymentRequest req) {
        return qrService.pay(auth.getName(), req);
    }
}