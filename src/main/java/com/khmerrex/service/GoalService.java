package com.khmerrex.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import com.khmerrex.dto.CardDtos.CardResponse;
import com.khmerrex.dto.GoalDtos.ContributeRequest;
import com.khmerrex.dto.GoalDtos.CreateGoalRequest;
import com.khmerrex.dto.GoalDtos.GoalResponse;
import com.khmerrex.dto.TransactionDtos.CreateTransactionRequest;
import com.khmerrex.entity.SavingGoal;
import com.khmerrex.exception.ApiException;
import com.khmerrex.repository.SavingGoalRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class GoalService {

    private final SavingGoalRepository repo;
    private final CardService cardService;
    private final TransactionService transactionService;
    private final NotificationService notificationService;

    @Transactional
    public GoalResponse create(String username, CreateGoalRequest req) {
        var user = cardService.requireUser(username);
        Long cardId = req.getLinkedCardId();
        if (cardId == null) {
            List<CardResponse> cards = cardService.listMine(username);
            if (cards.isEmpty()) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "Please create your main card first");
            }
            cardId = cards.get(0).getId();
        }

        SavingGoal g = SavingGoal.builder()
                .user(user)
                .name(req.getName())
                .description(req.getDescription())
                .targetAmount(req.getTargetAmount())
                .currency(req.getCurrency())
                .linkedCardId(cardId)
                .targetDate(req.getTargetDate())
                .returnedToWallet(false)
                .build();
        GoalResponse saved = toResponse(repo.save(g));

        try {
            notificationService.push(
                    user,
                    "GOAL",
                    "Goal Created",
                    String.format("New goal \"%s\" · Target: %s %.2f",
                            g.getName(), g.getCurrency(), g.getTargetAmount()));
        } catch (Exception ignored) {}

        return saved;
    }

    @Transactional(readOnly = true)
    public List<GoalResponse> list(String username) {
        var user = cardService.requireUser(username);
        return repo.findAll().stream()
                .filter(g -> g.getUser().getId().equals(user.getId()))
                .map(this::toResponse).toList();
    }

    @Transactional(isolation = Isolation.SERIALIZABLE)
    public GoalResponse contribute(String username, Long id, ContributeRequest req) {
        var user = cardService.requireUser(username);
        SavingGoal g = repo.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Goal not found"));
        if (!g.getUser().getId().equals(user.getId()))
            throw new ApiException(HttpStatus.FORBIDDEN, "Not your goal");
        if ("CANCELLED".equals(g.getStatus()))
            throw new ApiException(HttpStatus.BAD_REQUEST, "Goal is cancelled");
        if (g.isReturned())
            throw new ApiException(HttpStatus.BAD_REQUEST, "Goal funds were already returned to wallet");
        if ("COMPLETED".equals(g.getStatus()))
            throw new ApiException(HttpStatus.BAD_REQUEST, "Goal is already completed");
        if (req.getAmount() == null || req.getAmount().compareTo(BigDecimal.ZERO) <= 0)
            throw new ApiException(HttpStatus.BAD_REQUEST, "Amount must be greater than zero");

        // Prevent adding funds more than the remaining goal target amount
        BigDecimal remaining = g.getTargetAmount().subtract(g.getCurrentAmount());
        if (remaining.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Goal target amount is already reached");
        }
        if (req.getAmount().compareTo(remaining) > 0) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    String.format("Amount exceeds remaining goal target (max %s %.2f)",
                            g.getCurrency(), remaining));
        }

        List<CardResponse> cards = cardService.listMine(username);
        if (cards.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "No active main card found");
        }
        CardResponse mainCard = cards.get(0);

        CreateTransactionRequest txReq = new CreateTransactionRequest();
        txReq.setClientTxnId("goal-" + g.getId() + "-" + UUID.randomUUID());
        txReq.setType("EXPENSE");
        txReq.setCardId(mainCard.getId());
        txReq.setAmount(req.getAmount());
        txReq.setCurrency(mainCard.getCurrency());
        txReq.setCategory("Saving Goal");
        txReq.setDescription("Goal: " + g.getName());
        transactionService.createSingle(username, txReq);

        BigDecimal newAmount = g.getCurrentAmount().add(req.getAmount());
        g.setCurrentAmount(newAmount);
        if (newAmount.compareTo(g.getTargetAmount()) >= 0) {
            g.setStatus("COMPLETED");
            try {
                notificationService.push(
                        user,
                        "GOAL",
                        "Goal Completed",
                        String.format("You reached your goal \"%s\" (%s %.2f)!",
                                g.getName(), g.getCurrency(), g.getTargetAmount()));
            } catch (Exception ignored) {}
        } else {
            try {
                notificationService.push(
                        user,
                        "GOAL",
                        "Goal Funded",
                        String.format("-%s %.2f from %s for \"%s\" (%s %.2f / %s %.2f)",
                                mainCard.getCurrency(), req.getAmount(), mainCard.getName(),
                                g.getName(), g.getCurrency(), newAmount, g.getCurrency(), g.getTargetAmount()));
            } catch (Exception ignored) {}
        }
        return toResponse(repo.save(g));
    }

    @Transactional(isolation = Isolation.SERIALIZABLE)
    public GoalResponse returnToWallet(String username, Long id) {
        var user = cardService.requireUser(username);
        SavingGoal g = repo.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Goal not found"));
        if (!g.getUser().getId().equals(user.getId()))
            throw new ApiException(HttpStatus.FORBIDDEN, "Not your goal");
        if ("CANCELLED".equals(g.getStatus()))
            throw new ApiException(HttpStatus.BAD_REQUEST, "Goal is cancelled");
        if (!"COMPLETED".equals(g.getStatus()))
            throw new ApiException(HttpStatus.BAD_REQUEST, "Only completed goals can be returned to wallet");
        if (g.isReturned())
            throw new ApiException(HttpStatus.CONFLICT, "Goal funds already returned to wallet");

        List<CardResponse> cards = cardService.listMine(username);
        if (cards.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "No active main card found");
        }
        CardResponse mainCard = cards.get(0);

        if (g.getCurrentAmount().compareTo(BigDecimal.ZERO) > 0) {
            CreateTransactionRequest txReq = new CreateTransactionRequest();
            txReq.setClientTxnId("goal-return-" + g.getId() + "-" + UUID.randomUUID());
            txReq.setType("INCOME");
            txReq.setCardId(mainCard.getId());
            txReq.setAmount(g.getCurrentAmount());
            txReq.setCurrency(mainCard.getCurrency());
            txReq.setCategory("Goal Refund");
            txReq.setDescription("Returned completed goal: " + g.getName());
            transactionService.createSingle(username, txReq);
        }

        g.setReturnedToWallet(true);
        g.setReturnedAt(Instant.now());
        GoalResponse saved = toResponse(repo.save(g));

        try {
            notificationService.push(
                    user,
                    "GOAL",
                    "Goal Returned to Wallet",
                    String.format("+%s %.2f returned to %s from completed goal \"%s\"",
                            mainCard.getCurrency(), g.getCurrentAmount(), mainCard.getName(), g.getName()));
        } catch (Exception ignored) {}

        return saved;
    }

    @Transactional(isolation = Isolation.SERIALIZABLE)
    public void cancel(String username, Long id) {
        var user = cardService.requireUser(username);
        SavingGoal g = repo.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Goal not found"));
        if (!g.getUser().getId().equals(user.getId()))
            throw new ApiException(HttpStatus.FORBIDDEN, "Not your goal");

        if (!"CANCELLED".equals(g.getStatus())
                && !g.isReturned()
                && g.getCurrentAmount().compareTo(BigDecimal.ZERO) > 0) {
            List<CardResponse> cards = cardService.listMine(username);
            if (!cards.isEmpty()) {
                CardResponse mainCard = cards.get(0);
                CreateTransactionRequest txReq = new CreateTransactionRequest();
                txReq.setClientTxnId("goal-refund-" + g.getId() + "-" + UUID.randomUUID());
                txReq.setType("INCOME");
                txReq.setCardId(mainCard.getId());
                txReq.setAmount(g.getCurrentAmount());
                txReq.setCurrency(mainCard.getCurrency());
                txReq.setCategory("Goal Refund");
                txReq.setDescription("Cancelled goal refund: " + g.getName());
                transactionService.createSingle(username, txReq);
            }
        }

        g.setStatus("CANCELLED");
        repo.save(g);

        try {
            notificationService.push(
                    user,
                    "GOAL",
                    "Goal Cancelled",
                    String.format("Cancelled goal \"%s\"", g.getName()));
        } catch (Exception ignored) {}
    }

    private GoalResponse toResponse(SavingGoal g) {
        double pct = g.getTargetAmount().signum() <= 0 ? 0.0
                : g.getCurrentAmount()
                        .multiply(BigDecimal.valueOf(100))
                        .divide(g.getTargetAmount(), 2, RoundingMode.HALF_UP)
                        .doubleValue();
        return GoalResponse.builder()
                .id(g.getId())
                .name(g.getName())
                .description(g.getDescription())
                .targetAmount(g.getTargetAmount())
                .currentAmount(g.getCurrentAmount())
                .currency(g.getCurrency())
                .linkedCardId(g.getLinkedCardId())
                .targetDate(g.getTargetDate())
                .status(g.getStatus())
                .percentage(pct)
                .returnedToWallet(g.isReturned())
                .returnedAt(g.getReturnedAt())
                .createdAt(g.getCreatedAt())
                .build();
    }
}