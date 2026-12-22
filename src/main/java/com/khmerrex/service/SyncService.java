package com.khmerrex.service;

import com.khmerrex.dto.SyncDtos.*;
import com.khmerrex.dto.TransactionDtos.*;
import com.khmerrex.entity.Card;
import com.khmerrex.exception.ApiException;
import com.khmerrex.repository.CardRepository;
import com.khmerrex.repository.TransactionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
public class SyncService {

    private final TransactionService txService;
    private final CardService cardService;
    private final TransactionRepository txRepo;
    private final CardRepository cardRepo;

    /**
     * Accept a batch of offline-created transactions.
     * Each is idempotent by clientTxnId, so double-flushing is safe.
     * A rejected item does NOT abort the batch — others still process.
     */
    @Transactional
    public SyncBatchResponse acceptBatch(String username, SyncBatchRequest req) {
        List<SyncResult> results = new ArrayList<>();
        int accepted = 0, rejected = 0, duplicates = 0;

        for (OfflineTransaction t : req.getTransactions()) {
            try {
                var existing = txRepo.findByClientTxnId(t.getClientTxnId());
                if (existing.isPresent()) {
                    duplicates++;
                    results.add(SyncResult.builder()
                            .clientTxnId(t.getClientTxnId())
                            .status("DUPLICATE")
                            .serverTransactionId(existing.get().getId())
                            .serverReference(existing.get().getReference())
                            .build());
                    continue;
                }

                TransactionResponse created;
                String type = t.getType().toUpperCase();
                if (type.equals("TRANSFER")) {
                    if (t.getSourceCardId() == null || t.getDestinationCardId() == null) {
                        throw new ApiException(HttpStatus.BAD_REQUEST, "Transfer needs both cards");
                    }
                    TransferRequest tr = new TransferRequest();
                    tr.setClientTxnId(t.getClientTxnId());
                    tr.setSourceCardId(t.getSourceCardId());
                    tr.setDestinationCardId(t.getDestinationCardId());
                    tr.setAmount(t.getAmount());
                    tr.setCurrency(t.getCurrency());
                    tr.setCategory(t.getCategory());
                    tr.setDescription(t.getDescription());
                    tr.setTxnDate(t.getTxnDate());
                    created = txService.transfer(username, tr);
                } else {
                    CreateTransactionRequest cr = new CreateTransactionRequest();
                    cr.setClientTxnId(t.getClientTxnId());
                    cr.setType(type);
                    cr.setCardId(t.getSourceCardId() != null ? t.getSourceCardId() : t.getDestinationCardId());
                    cr.setAmount(t.getAmount());
                    cr.setCurrency(t.getCurrency());
                    cr.setCategory(t.getCategory());
                    cr.setDescription(t.getDescription());
                    cr.setRecipientName(t.getRecipientName());
                    cr.setRecipientPhone(t.getRecipientPhone());
                    cr.setTxnDate(t.getTxnDate());
                    created = txService.createSingle(username, cr);
                }

                accepted++;
                results.add(SyncResult.builder()
                        .clientTxnId(t.getClientTxnId())
                        .status("SYNCED")
                        .serverTransactionId(created.getId())
                        .serverReference(created.getReference())
                        .build());
            } catch (Exception ex) {
                rejected++;
                results.add(SyncResult.builder()
                        .clientTxnId(t.getClientTxnId())
                        .status("REJECTED")
                        .error(ex.getMessage())
                        .build());
            }
        }

        return SyncBatchResponse.builder()
                .results(results)
                .accepted(accepted)
                .rejected(rejected)
                .duplicates(duplicates)
                .build();
    }

    /**
     * Lightweight change feed for the client. Returns fresh balances
     * for every active card, plus a server timestamp so the device can
     * update its "lastSyncAt" watermark.
     */
    @Transactional(readOnly = true)
    public SyncChangesResponse changes(String username) {
        var user = cardService.requireUser(username);
        var cards = cardRepo.findByUserIdAndStatus(user.getId(), "ACTIVE");
        List<CardSnapshot> snapshots = cards.stream().map(c -> CardSnapshot.builder()
                .id(c.getId())
                .balance(c.getBalance())
                .lastServerBalance(c.getBalance())
                .currency(c.getCurrency())
                .updatedAt(c.getUpdatedAt())
                .build()).toList();

        return SyncChangesResponse.builder()
                .cards(snapshots)
                .serverTime(Instant.now())
                .lastTransactionId(txRepo.findTopByOrderByIdDesc()
                        .map(t -> t.getId()).orElse(0L))
                .build();
    }
}