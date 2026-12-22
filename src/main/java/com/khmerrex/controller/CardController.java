package com.khmerrex.controller;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.khmerrex.dto.CardDtos.AmountRequest;
import com.khmerrex.dto.CardDtos.CardResponse;
import com.khmerrex.dto.CardDtos.CreateCardRequest;
import com.khmerrex.dto.CardDtos.UpdateCardRequest;
import com.khmerrex.dto.TransactionDtos.CreateTransactionRequest;
import com.khmerrex.dto.TransactionDtos.LedgerEntryResponse;
import com.khmerrex.dto.TransactionDtos.TransactionResponse;
import com.khmerrex.service.CardService;
import com.khmerrex.service.TransactionService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/cards")
@RequiredArgsConstructor
public class CardController {

    private final CardService cardService;
    private final TransactionService txService;

    @GetMapping
    public List<CardResponse> list(Authentication auth) {
        return cardService.listMine(auth.getName());
    }

    @GetMapping("/{id}")
    public CardResponse get(Authentication auth, @PathVariable Long id) {
        return cardService.getOne(auth.getName(), id);
    }

    @PostMapping
    public CardResponse create(Authentication auth, @Valid @RequestBody CreateCardRequest req) {
        return cardService.create(auth.getName(), req);
    }

    @PutMapping("/{id}")
    public CardResponse update(Authentication auth, @PathVariable Long id,
                               @Valid @RequestBody UpdateCardRequest req) {
        return cardService.update(auth.getName(), id, req);
    }

    @PatchMapping("/{id}/archive")
    public CardResponse archive(Authentication auth, @PathVariable Long id) {
        return cardService.archive(auth.getName(), id);
    }

    @GetMapping("/{id}/balance")
    public BigDecimal balance(Authentication auth, @PathVariable Long id) {
        return cardService.balance(auth.getName(), id);
    }

    @PostMapping("/{id}/fund")
    public CardResponse fundCard(Authentication auth, @PathVariable Long id,
                                 @Valid @RequestBody AmountRequest req) {
        CardResponse card = cardService.getOne(auth.getName(), id);
        CreateTransactionRequest txReq = buildCardActionTx(card, "DEPOSIT", "Deposit", req);
        txService.createSingle(auth.getName(), txReq);
        return cardService.getOne(auth.getName(), id);
    }

    @PostMapping("/{id}/withdraw")
    public CardResponse withdrawCard(Authentication auth, @PathVariable Long id,
                                     @Valid @RequestBody AmountRequest req) {
        CardResponse card = cardService.getOne(auth.getName(), id);
        CreateTransactionRequest txReq = buildCardActionTx(card, "WITHDRAWAL", "Withdrawal", req);
        txService.createSingle(auth.getName(), txReq);
        return cardService.getOne(auth.getName(), id);
    }

    @GetMapping("/{id}/transactions")
    public List<TransactionResponse> cardTransactions(Authentication auth, @PathVariable Long id) {
        return txService.listForCard(auth.getName(), id);
    }

    @GetMapping("/{id}/ledger")
    public List<LedgerEntryResponse> ledger(Authentication auth, @PathVariable Long id) {
        return txService.ledgerForCard(auth.getName(), id);
    }

    private CreateTransactionRequest buildCardActionTx(
            CardResponse card, String type, String category, AmountRequest req) {
        CreateTransactionRequest txReq = new CreateTransactionRequest();
        txReq.setClientTxnId(req.getClientTxnId() != null && !req.getClientTxnId().isBlank()
                ? req.getClientTxnId()
                : UUID.randomUUID().toString());
        txReq.setType(type);
        txReq.setCardId(card.getId());
        txReq.setAmount(req.getAmount());
        txReq.setCurrency(card.getCurrency());
        txReq.setCategory(category);
        txReq.setDescription(req.getDescription() != null && !req.getDescription().isBlank()
                ? req.getDescription().trim()
                : null);
        txReq.setTxnDate(req.getTxnDate() != null ? req.getTxnDate() : Instant.now());
        return txReq;
    }
}