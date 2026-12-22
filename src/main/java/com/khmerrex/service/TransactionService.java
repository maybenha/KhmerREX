package com.khmerrex.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import com.khmerrex.dto.TransactionDtos.CreateTransactionRequest;
import com.khmerrex.dto.TransactionDtos.LedgerEntryResponse;
import com.khmerrex.dto.TransactionDtos.TransactionResponse;
import com.khmerrex.dto.TransactionDtos.TransferRequest;
import com.khmerrex.entity.Card;
import com.khmerrex.entity.Transaction;
import com.khmerrex.entity.User;
import com.khmerrex.entity.WalletLedger;
import com.khmerrex.exception.ApiException;
import com.khmerrex.repository.CardRepository;
import com.khmerrex.repository.TransactionRepository;
import com.khmerrex.repository.WalletLedgerRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class TransactionService {

    private static final ZoneId PHNOM_PENH_ZONE = ZoneId.of("Asia/Phnom_Penh");
    private static final BigDecimal KHR_PER_USD = new BigDecimal("4000");
    private static final BigDecimal MAX_DAILY_WITHDRAWAL_USD = new BigDecimal("5000");
    private static final BigDecimal MAX_DAILY_STANDARD_USD = new BigDecimal("10000");

    private final TransactionRepository txRepo;
    private final WalletLedgerRepository ledgerRepo;
    private final CardRepository cardRepo;
    private final CardService cardService;
    private final BudgetService budgetService;
    private final NotificationService notificationService;

    @Transactional(isolation = Isolation.SERIALIZABLE)
    public TransactionResponse createSingle(String username, CreateTransactionRequest req) {
        var existing = txRepo.findByClientTxnId(req.getClientTxnId());
        if (existing.isPresent()) return toResponse(existing.get());

        String type = req.getType().toUpperCase();
        if (!List.of("INCOME", "EXPENSE", "DEPOSIT", "WITHDRAWAL", "PAYMENT", "ADJUSTMENT").contains(type))
            throw new ApiException(HttpStatus.BAD_REQUEST, "Unsupported type: " + type);

        Card card = cardService.requireOwnedCard(username, req.getCardId());
        if (!"ACTIVE".equals(card.getStatus()))
            throw new ApiException(HttpStatus.BAD_REQUEST, "Card is not active");
        if (!card.getCurrency().equalsIgnoreCase(req.getCurrency()))
            throw new ApiException(HttpStatus.BAD_REQUEST, "Currency mismatch with card");

        BigDecimal amount = req.getAmount();
        if (amount == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Amount is required");
        }

        boolean isCredit = type.equals("INCOME") || type.equals("DEPOSIT");
        boolean isDebit  = type.equals("EXPENSE") || type.equals("WITHDRAWAL") || type.equals("PAYMENT");
        if (type.equals("ADJUSTMENT")) {
            if (amount.signum() == 0) throw new ApiException(HttpStatus.BAD_REQUEST, "Amount cannot be 0");
            isCredit = amount.signum() > 0;
            isDebit  = amount.signum() < 0;
            amount = amount.abs();
        } else if (amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Amount must be greater than zero");
        }

        String category = req.getCategory() != null ? req.getCategory().trim() : "";
        boolean isInternalRefund = "Goal Refund".equalsIgnoreCase(category)
                || "Budget Refund".equalsIgnoreCase(category);
        if (!type.equals("ADJUSTMENT") && !isInternalRefund) {
            enforceDailyLimit(card.getUser(), type, amount, card.getCurrency());
        }

        String normalizedDescription = (req.getDescription() != null && !req.getDescription().isBlank())
                ? req.getDescription().trim()
                : null;

        Transaction tx = Transaction.builder()
                .reference(generateReference())
                .clientTxnId(req.getClientTxnId())
                .user(card.getUser())
                .type(type)
                .sourceCard(isDebit ? card : null)
                .destinationCard(isCredit ? card : null)
                .amount(amount)
                .currency(card.getCurrency())
                .category(req.getCategory())
                .description(normalizedDescription)
                .recipientName(req.getRecipientName())
                .recipientPhone(req.getRecipientPhone())
                .status("COMPLETED")
                .txnDate(req.getTxnDate() != null ? req.getTxnDate() : Instant.now())
                .build();
        tx = txRepo.save(tx);

        if (isDebit) applyDebit(card, amount, tx, type);
        else applyCredit(card, amount, tx, type);

        if (isDebit && "EXPENSE".equals(type)) {
            try { budgetService.onExpense(card.getUser(), req.getCategory()); }
            catch (Exception ignored) {}
        }

        pushSingleTxnNotification(card, tx, type, amount);

        return toResponse(tx);
    }

    @Transactional(isolation = Isolation.SERIALIZABLE)
    public TransactionResponse transfer(String username, TransferRequest req) {
        var existing = txRepo.findByClientTxnId(req.getClientTxnId());
        if (existing.isPresent()) return toResponse(existing.get());

        if (req.getSourceCardId().equals(req.getDestinationCardId()))
            throw new ApiException(HttpStatus.BAD_REQUEST, "Source and destination must differ");

        Card src = cardService.requireOwnedCard(username, req.getSourceCardId());
        Card dst = cardService.requireOwnedCard(username, req.getDestinationCardId());

        if (!"ACTIVE".equals(src.getStatus()) || !"ACTIVE".equals(dst.getStatus()))
            throw new ApiException(HttpStatus.BAD_REQUEST, "Both cards must be active");
        if (!src.getCurrency().equalsIgnoreCase(dst.getCurrency()))
            throw new ApiException(HttpStatus.BAD_REQUEST, "Currency mismatch between cards");
        if (!src.getCurrency().equalsIgnoreCase(req.getCurrency()))
            throw new ApiException(HttpStatus.BAD_REQUEST, "Currency mismatch");
        if (req.getAmount() == null || req.getAmount().compareTo(BigDecimal.ZERO) <= 0)
            throw new ApiException(HttpStatus.BAD_REQUEST, "Amount must be greater than zero");

        enforceDailyLimit(src.getUser(), "TRANSFER", req.getAmount(), src.getCurrency());

        Transaction tx = Transaction.builder()
                .reference(generateReference())
                .clientTxnId(req.getClientTxnId())
                .user(src.getUser())
                .type("TRANSFER")
                .sourceCard(src)
                .destinationCard(dst)
                .amount(req.getAmount())
                .currency(src.getCurrency())
                .category(req.getCategory())
                .description(req.getDescription())
                .status("COMPLETED")
                .txnDate(req.getTxnDate() != null ? req.getTxnDate() : Instant.now())
                .build();
        tx = txRepo.save(tx);

        applyDebit(src, req.getAmount(), tx, "TRANSFER_OUT");
        applyCredit(dst, req.getAmount(), tx, "TRANSFER_IN");

        try {
            notificationService.push(
                    src.getUser(),
                    "TRANSACTION",
                    "Transfer Completed",
                    String.format("%s %.2f transferred from %s to %s",
                            src.getCurrency(), req.getAmount(), src.getName(), dst.getName()));
        } catch (Exception ignored) {}

        return toResponse(tx);
    }

    @Transactional(isolation = Isolation.SERIALIZABLE)
    public TransactionResponse createQrPayment(String username,
                                               Card sender,
                                               Card receiver,
                                               String clientTxnId,
                                               BigDecimal debitAmount,
                                               BigDecimal creditAmount,
                                               String category,
                                               String description) {

        var existing = txRepo.findByClientTxnId(clientTxnId);
        if (existing.isPresent()) return toResponse(existing.get());

        if (debitAmount == null || debitAmount.compareTo(BigDecimal.ZERO) <= 0
                || creditAmount == null || creditAmount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Amount must be greater than zero");
        }

        enforceDailyLimit(sender.getUser(), "PAYMENT", debitAmount, sender.getCurrency());

        String finalCategory = (category != null && !category.isBlank()) ? category.trim() : "QR Transfer";
        String senderDesc = (description != null && !description.isBlank())
                ? description.trim()
                : "Transfer to " + receiver.getUser().getFullName();
        String receiverDesc = "From " + sender.getUser().getFullName()
                + ((description != null && !description.isBlank()) ? " · " + description.trim() : "");

        Instant now = Instant.now();

        Transaction senderTx = Transaction.builder()
                .reference(generateReference())
                .clientTxnId(clientTxnId)
                .user(sender.getUser())
                .type("PAYMENT")
                .sourceCard(sender)
                .destinationCard(receiver)
                .amount(debitAmount)
                .currency(sender.getCurrency())
                .category(finalCategory)
                .description(senderDesc)
                .recipientName(receiver.getUser().getFullName())
                .recipientPhone(receiver.getUser().getPhoneNumber())
                .status("COMPLETED")
                .txnDate(now)
                .build();
        senderTx = txRepo.save(senderTx);

        Transaction receiverTx = Transaction.builder()
                .reference(generateReference())
                .clientTxnId(clientTxnId + "-IN")
                .user(receiver.getUser())
                .type("INCOME")
                .sourceCard(sender)
                .destinationCard(receiver)
                .amount(creditAmount)
                .currency(receiver.getCurrency())
                .category(finalCategory)
                .description(receiverDesc)
                .recipientName(sender.getUser().getFullName())
                .recipientPhone(sender.getUser().getPhoneNumber())
                .status("COMPLETED")
                .txnDate(now)
                .build();
        receiverTx = txRepo.save(receiverTx);

        applyDebit(sender, debitAmount, senderTx, "QR_PAYMENT_OUT");
        applyCredit(receiver, creditAmount, receiverTx, "QR_PAYMENT_IN");

        try {
            notificationService.push(
                    sender.getUser(),
                    "TRANSACTION",
                    "Transfer Sent",
                    String.format("-%s %.2f sent to %s (%s)",
                            sender.getCurrency(), debitAmount, receiver.getUser().getFullName(), finalCategory));
            notificationService.push(
                    receiver.getUser(),
                    "TRANSACTION",
                    "Money Received",
                    String.format("+%s %.2f received from %s (%s)",
                            receiver.getCurrency(), creditAmount, sender.getUser().getFullName(), finalCategory));
        } catch (Exception ignored) {}

        return toResponse(senderTx);
    }

    // ---------- DAILY LIMIT ENFORCEMENT (00:00–23:59 Phnom Penh) ----------
    private void enforceDailyLimit(User user, String type, BigDecimal amount, String currency) {
        boolean isWithdraw = "WITHDRAWAL".equalsIgnoreCase(type);
        BigDecimal maxDailyUsd = isWithdraw ? MAX_DAILY_WITHDRAWAL_USD : MAX_DAILY_STANDARD_USD;

        LocalDate ppToday = LocalDate.now(PHNOM_PENH_ZONE);
        Instant startOfDay = ppToday.atStartOfDay(PHNOM_PENH_ZONE).toInstant();
        Instant endOfDay = ppToday.plusDays(1).atStartOfDay(PHNOM_PENH_ZONE).toInstant();

        BigDecimal usedTodayUsd = BigDecimal.ZERO;
        List<Transaction> userTxns = txRepo.findByUserIdOrderByTxnDateDesc(user.getId());
        for (Transaction t : userTxns) {
            if (!type.equalsIgnoreCase(t.getType())) continue;
            if (!"COMPLETED".equalsIgnoreCase(t.getStatus())) continue;
            Instant txnTime = t.getTxnDate();
            if (txnTime == null || txnTime.isBefore(startOfDay) || !txnTime.isBefore(endOfDay)) {
                continue;
            }
            usedTodayUsd = usedTodayUsd.add(toUsd(t.getAmount(), t.getCurrency()));
        }

        BigDecimal requestedUsd = toUsd(amount, currency);
        if (usedTodayUsd.add(requestedUsd).compareTo(maxDailyUsd) > 0) {
            BigDecimal remainingUsd = maxDailyUsd.subtract(usedTodayUsd).max(BigDecimal.ZERO)
                    .setScale(2, RoundingMode.HALF_UP);
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    String.format("Daily %s limit exceeded. Max $%,.2f/day (00:00–23:59 Phnom Penh). Remaining today: $%,.2f",
                            type.toLowerCase(), maxDailyUsd, remainingUsd)
            );
        }
    }

    private BigDecimal toUsd(BigDecimal amount, String currency) {
        if (amount == null) return BigDecimal.ZERO;
        if ("KHR".equalsIgnoreCase(currency)) {
            return amount.divide(KHR_PER_USD, 6, RoundingMode.HALF_UP);
        }
        return amount;
    }

    // ---------- QUERIES ----------

    @Transactional(readOnly = true)
    public List<TransactionResponse> listMine(String username) {
        User user = cardService.requireUser(username);
        return txRepo.findByUserIdOrderByTxnDateDesc(user.getId()).stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<TransactionResponse> listForCard(String username, Long cardId) {
        User user = cardService.requireOwnedCard(username, cardId).getUser();
        return txRepo.findByUserIdAndSourceCardIdOrUserIdAndDestinationCardIdOrderByTxnDateDesc(
                user.getId(), cardId, user.getId(), cardId).stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public TransactionResponse getOne(String username, Long txId) {
        Transaction tx = txRepo.findById(txId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Transaction not found"));
        if (!tx.getUser().getUsername().equals(username))
            throw new ApiException(HttpStatus.FORBIDDEN, "Not your transaction");
        return toResponse(tx);
    }

    @Transactional(readOnly = true)
    public List<LedgerEntryResponse> ledgerForCard(String username, Long cardId) {
        cardService.requireOwnedCard(username, cardId);
        return ledgerRepo.findAll().stream()
                .filter(l -> l.getCard().getId().equals(cardId))
                .map(l -> LedgerEntryResponse.builder()
                        .id(l.getId())
                        .cardId(l.getCard().getId())
                        .transactionId(l.getTransaction() != null ? l.getTransaction().getId() : null)
                        .delta(l.getDelta())
                        .balanceAfter(l.getBalanceAfter())
                        .reason(l.getReason())
                        .createdAt(l.getCreatedAt())
                        .build())
                .toList();
    }

    // ---------- NOTIFICATION HELPER ----------
    private void pushSingleTxnNotification(Card card, Transaction tx, String type, BigDecimal amount) {
        try {
            String category = tx.getCategory() != null ? tx.getCategory() : "";
            String amtText = String.format("%s %.2f", card.getCurrency(), amount);
            String desc = (tx.getDescription() != null && !tx.getDescription().isBlank())
                    ? tx.getDescription()
                    : category;
            String customDesc = (tx.getDescription() != null && !tx.getDescription().isBlank())
                    ? tx.getDescription().trim()
                    : "";

            if ("Saving Goal".equalsIgnoreCase(category) || "Goal Refund".equalsIgnoreCase(category)) {
                return;
            }

            if ("Budget".equalsIgnoreCase(category)) {
                notificationService.push(
                        card.getUser(),
                        "BUDGET",
                        "Budget Set",
                        String.format("-%s from %s · %s", amtText, card.getName(), desc));
                return;
            }

            if ("Budget Refund".equalsIgnoreCase(category)) {
                notificationService.push(
                        card.getUser(),
                        "BUDGET",
                        "Budget Refunded",
                        String.format("+%s returned to %s · %s", amtText, card.getName(), desc));
                return;
            }

            switch (type) {
                case "INCOME" -> notificationService.push(
                        card.getUser(),
                        "TRANSACTION",
                        "Income Added",
                        String.format("+%s to %s%s", amtText, card.getName(),
                                desc.isBlank() ? "" : " · " + desc));
                case "EXPENSE" -> notificationService.push(
                        card.getUser(),
                        "TRANSACTION",
                        "Expense Recorded",
                        String.format("-%s from %s%s", amtText, card.getName(),
                                desc.isBlank() ? "" : " · " + desc));
                case "DEPOSIT" -> notificationService.push(
                        card.getUser(),
                        "TRANSACTION",
                        "Deposit Successful",
                        String.format("+%s deposited to %s%s", amtText, card.getName(),
                                customDesc.isBlank() ? "" : " · " + customDesc));
                case "WITHDRAWAL" -> notificationService.push(
                        card.getUser(),
                        "TRANSACTION",
                        "Withdrawal Successful",
                        String.format("-%s withdrawn from %s%s", amtText, card.getName(),
                                customDesc.isBlank() ? "" : " · " + customDesc));
                case "PAYMENT" -> notificationService.push(
                        card.getUser(),
                        "TRANSACTION",
                        "Payment Sent",
                        String.format("-%s from %s%s", amtText, card.getName(),
                                desc.isBlank() ? "" : " · " + desc));
                default -> notificationService.push(
                        card.getUser(),
                        "TRANSACTION",
                        "Card Adjusted",
                        String.format("%s adjusted on %s", amtText, card.getName()));
            }
        } catch (Exception ignored) {}
    }

    // ---------- LEDGER PRIMITIVES ----------
    private void applyDebit(Card card, BigDecimal amount, Transaction tx, String reason) {
        if (card.getBalance().compareTo(amount) < 0) {
            throw new ApiException(HttpStatus.CONFLICT, "Insufficient balance in card " + card.getName());
        }
        BigDecimal newBalance = card.getBalance().subtract(amount);
        card.setBalance(newBalance);
        cardRepo.save(card);
        ledgerRepo.save(WalletLedger.builder()
                .card(card)
                .transaction(tx)
                .delta(amount.negate())
                .balanceAfter(newBalance)
                .reason(reason)
                .build());
    }

    private void applyCredit(Card card, BigDecimal amount, Transaction tx, String reason) {
        BigDecimal newBalance = card.getBalance().add(amount);
        card.setBalance(newBalance);
        cardRepo.save(card);
        ledgerRepo.save(WalletLedger.builder()
                .card(card)
                .transaction(tx)
                .delta(amount)
                .balanceAfter(newBalance)
                .reason(reason)
                .build());
    }

    private String generateReference() {
        return "KHRX-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
    }

    private TransactionResponse toResponse(Transaction t) {
        return TransactionResponse.builder()
                .id(t.getId())
                .userId(t.getUser().getId())
                .reference(t.getReference())
                .clientTxnId(t.getClientTxnId())
                .type(t.getType())
                .amount(t.getAmount())
                .currency(t.getCurrency())
                .category(t.getCategory())
                .description(t.getDescription())
                .recipientName(t.getRecipientName())
                .recipientPhone(t.getRecipientPhone())
                .sourceCardId(t.getSourceCard() != null ? t.getSourceCard().getId() : null)
                .destinationCardId(t.getDestinationCard() != null ? t.getDestinationCard().getId() : null)
                .status(t.getStatus())
                .txnDate(t.getTxnDate())
                .build();
    }
}