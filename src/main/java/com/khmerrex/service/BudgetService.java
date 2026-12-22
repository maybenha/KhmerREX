package com.khmerrex.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.khmerrex.dto.BudgetDtos.BudgetHistoryItem;
import com.khmerrex.dto.BudgetDtos.BudgetResponse;
import com.khmerrex.dto.BudgetDtos.CreateBudgetRequest;
import com.khmerrex.dto.BudgetDtos.UpdateBudgetRequest;
import com.khmerrex.entity.Budget;
import com.khmerrex.entity.Transaction;
import com.khmerrex.entity.User;
import com.khmerrex.exception.ApiException;
import com.khmerrex.repository.BudgetRepository;
import com.khmerrex.repository.CardRepository;
import com.khmerrex.repository.TransactionRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class BudgetService {

    private final BudgetRepository budgetRepo;
    private final TransactionRepository txRepo;
    private final CardRepository cardRepo;
    private final CardService cardService;
    private final NotificationService notificationService;
    private static final ZoneId ZONE = ZoneId.of("Asia/Phnom_Penh");
    private static final BigDecimal KHR_PER_USD = new BigDecimal("4000");

    // ---------- CREATE (planning only — no debit) ----------
    @Transactional
    public BudgetResponse create(String username, CreateBudgetRequest req) {
        var user = cardService.requireUser(username);

        String periodType = req.getPeriodType().trim().toUpperCase();
        LocalDate start = normalizeStart(req.getPeriodStart(), periodType);
        LocalDate end = computeEnd(start, periodType);

        String resolvedCategory = (req.getCategory() == null || req.getCategory().isBlank())
                ? "Overall"
                : req.getCategory().trim();

        // If submitted in KHR, convert to USD and store as USD
        BigDecimal limitUsd = req.getMonthlyLimit();
        String currency = req.getCurrency() == null ? "USD" : req.getCurrency().trim().toUpperCase();
        if ("KHR".equalsIgnoreCase(currency)) {
            limitUsd = limitUsd.divide(KHR_PER_USD, 2, RoundingMode.HALF_UP);
            currency = "USD";
        }

        Budget b = Budget.builder()
                .user(user)
                .category(resolvedCategory)
                .description(req.getDescription())
                .monthlyLimit(limitUsd)
                .currency(currency)
                .periodType(periodType)
                .periodStart(start)
                .periodEnd(end)
                .lastAlertedThreshold(0)
                .refunded(false)
                .build();
        return toResponse(budgetRepo.save(b), user.getId());
    }

    // ---------- LIST ----------
    @Transactional
    public List<BudgetResponse> list(String username) {
        var user = cardService.requireUser(username);
        refundExpiredBudgets(user);
        return budgetRepo.findByUserIdOrderByPeriodStartDesc(user.getId())
                .stream().map(b -> toResponse(b, user.getId())).toList();
    }

    @Transactional
    public List<BudgetHistoryItem> history(String username, LocalDate from, LocalDate to) {
        var user = cardService.requireUser(username);
        refundExpiredBudgets(user);
        LocalDate today = LocalDate.now(ZONE);
        return budgetRepo.findByUserIdOrderByPeriodStartDesc(user.getId())
                .stream()
                .filter(b -> !b.getPeriodEnd().isBefore(from) && !b.getPeriodStart().isAfter(to))
                .map(b -> {
                    BigDecimal spent = spentInPeriod(user.getId(), b.getCategory(), b.getPeriodStart(), b.getPeriodEnd());
                    double pct = b.getMonthlyLimit().signum() == 0 ? 0
                            : spent.divide(b.getMonthlyLimit(), 4, RoundingMode.HALF_UP)
                                    .multiply(BigDecimal.valueOf(100)).doubleValue();
                    boolean active = !today.isBefore(b.getPeriodStart()) && !today.isAfter(b.getPeriodEnd());
                    return BudgetHistoryItem.builder()
                            .id(b.getId()).category(b.getCategory()).description(b.getDescription())
                            .limit(b.getMonthlyLimit()).spent(spent).percentageUsed(pct)
                            .currency(b.getCurrency()).periodType(b.getPeriodType())
                            .periodStart(b.getPeriodStart()).periodEnd(b.getPeriodEnd())
                            .active(active)
                            .refunded(Boolean.TRUE.equals(b.getRefunded()))
                            .build();
                }).toList();
    }

    // ---------- UPDATE ----------
    @Transactional
    public BudgetResponse update(String username, Long id, UpdateBudgetRequest req) {
        var user = cardService.requireUser(username);
        Budget b = budgetRepo.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Budget not found"));
        if (!b.getUser().getId().equals(user.getId()))
            throw new ApiException(HttpStatus.FORBIDDEN, "Not your budget");
        if (Boolean.TRUE.equals(b.getRefunded()))
            throw new ApiException(HttpStatus.BAD_REQUEST, "Ended budget has already expired");

        if (req.getMonthlyLimit() != null) {
            b.setMonthlyLimit(req.getMonthlyLimit());
        }
        if (req.getDescription() != null) b.setDescription(req.getDescription());
        b.setLastAlertedThreshold(0);
        return toResponse(budgetRepo.save(b), user.getId());
    }

    // ---------- DELETE ----------
    @Transactional
    public void delete(String username, Long id) {
        var user = cardService.requireUser(username);
        Budget b = budgetRepo.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Budget not found"));
        if (!b.getUser().getId().equals(user.getId()))
            throw new ApiException(HttpStatus.FORBIDDEN, "Not your budget");
        budgetRepo.delete(b);
    }

    // ---------- MARK EXPIRED ----------
    @Transactional
    public void refundExpiredBudgets(User user) {
        LocalDate today = LocalDate.now(ZONE);
        List<Budget> budgets = budgetRepo.findByUserIdOrderByPeriodStartDesc(user.getId());
        for (Budget b : budgets) {
            if (Boolean.TRUE.equals(b.getRefunded())) continue;
            if (!b.getPeriodEnd().isBefore(today)) continue;
            b.setRefunded(true);
            budgetRepo.save(b);
        }
    }

    // ---------- ALERT HOOK (runs on every EXPENSE) ----------
    @Transactional
    public void onExpense(User user, String category) {
        String cleanCat = category == null ? "" : category.trim();
        if ("Saving Goal".equalsIgnoreCase(cleanCat) || "Goal Refund".equalsIgnoreCase(cleanCat)) {
            return;
        }

        LocalDate today = LocalDate.now(ZONE);
        var active = budgetRepo.findActiveOnDate(user.getId(), today).stream()
                .filter(b -> !Boolean.TRUE.equals(b.getRefunded()))
                .filter(b -> isOverallCategory(b.getCategory())
                        || (!cleanCat.isBlank() && b.getCategory() != null
                        && cleanCat.equalsIgnoreCase(b.getCategory().trim())))
                .toList();

        if (active.isEmpty()) {
            try {
                notificationService.push(
                        user,
                        "BUDGET",
                        "No budget planned",
                        cleanCat.isBlank()
                                ? "You recorded an expense without an active budget plan."
                                : String.format("You spent in %s without a planned budget. Consider setting one.", cleanCat));
            } catch (Exception ignored) {}
            return;
        }

        for (Budget b : active) {
            if (b.getMonthlyLimit().signum() <= 0) continue;
            BigDecimal spent = spentInPeriod(user.getId(), b.getCategory(), b.getPeriodStart(), b.getPeriodEnd());
            BigDecimal limit = b.getMonthlyLimit();
            BigDecimal over = spent.subtract(limit).setScale(2, RoundingMode.HALF_UP);
            String limitStr = limit.setScale(2, RoundingMode.HALF_UP).toPlainString();
            String spentStr = spent.setScale(2, RoundingMode.HALF_UP).toPlainString();

            if (spent.compareTo(limit) > 0) {
                if (b.getLastAlertedThreshold() < 101) {
                    b.setLastAlertedThreshold(101);
                    budgetRepo.save(b);
                    try {
                        notificationService.push(
                                user,
                                "BUDGET",
                                "Over budget: " + b.getCategory(),
                                String.format(
                                        "You spent %s %s in %s (limit %s %s). Over by %s %s. Please keep spending within your limit.",
                                        b.getCurrency(), spentStr,
                                        b.getCategory(),
                                        b.getCurrency(), limitStr,
                                        b.getCurrency(), over.toPlainString()));
                    } catch (Exception ignored) {}
                }
            } else if (spent.compareTo(limit) == 0) {
                if (b.getLastAlertedThreshold() < 100) {
                    b.setLastAlertedThreshold(100);
                    budgetRepo.save(b);
                    try {
                        notificationService.push(
                                user,
                                "BUDGET",
                                "Budget complete: " + b.getCategory(),
                                String.format(
                                        "Great job! You spent exactly %s %s on %s. Budget complete.",
                                        b.getCurrency(), limitStr, b.getCategory()));
                    } catch (Exception ignored) {}
                }
            } else {
                BigDecimal remaining = limit.subtract(spent).setScale(2, RoundingMode.HALF_UP);
                double pct = spent.divide(limit, 4, RoundingMode.HALF_UP)
                        .multiply(BigDecimal.valueOf(100)).doubleValue();
                int threshold = pct >= 90 ? 90 : pct >= 75 ? 75 : 0;
                if (threshold > b.getLastAlertedThreshold()) {
                    b.setLastAlertedThreshold(threshold);
                    budgetRepo.save(b);
                    try {
                        notificationService.push(
                                user,
                                "BUDGET",
                                "Budget progress: " + b.getCategory(),
                                String.format(
                                        "You spent %s %s of %s %s in %s. %s %s more to complete.",
                                        b.getCurrency(), spentStr,
                                        b.getCurrency(), limitStr,
                                        b.getCategory(),
                                        b.getCurrency(), remaining.toPlainString()));
                    } catch (Exception ignored) {}
                }
            }
        }
    }

    // ---------- HELPERS ----------
    private boolean isOverallCategory(String category) {
        if (category == null || category.isBlank()) return true;
        String c = category.trim();
        return "Overall".equalsIgnoreCase(c)
                || "All".equalsIgnoreCase(c)
                || "General".equalsIgnoreCase(c);
    }

    // Keep exact user-selected start date
    private LocalDate normalizeStart(LocalDate d, String type) {
        return switch (type) {
            case "DAY", "WEEK", "MONTH" -> d;
            default -> throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid periodType");
        };
    }

    // DAY: same day | WEEK: 7 days (Day 1 -> Day 7) | MONTH: 30 days (Day 1 -> Day 30)
    private LocalDate computeEnd(LocalDate start, String type) {
        return switch (type) {
            case "DAY" -> start;
            case "WEEK" -> start.plusDays(6);
            case "MONTH" -> start.plusDays(29);
            default -> start;
        };
    }

    private BigDecimal spentInPeriod(Long userId, String category, LocalDate from, LocalDate to) {
        Instant fromI = from.atStartOfDay(ZONE).toInstant();
        Instant toI = to.plusDays(1).atStartOfDay(ZONE).toInstant();
        boolean overall = isOverallCategory(category);

        return txRepo.findAll().stream()
                .filter(t -> t.getUser() != null && t.getUser().getId().equals(userId))
                .filter(t -> "EXPENSE".equals(t.getType()) || "PAYMENT".equals(t.getType()))
                .filter(t -> t.getCategory() == null
                        || (!"Saving Goal".equalsIgnoreCase(t.getCategory().trim())
                        && !"Goal Refund".equalsIgnoreCase(t.getCategory().trim())))
                .filter(t -> overall || (t.getCategory() != null && category.equalsIgnoreCase(t.getCategory())))
                .filter(t -> t.getDescription() == null
                        || (!t.getDescription().startsWith("Budget:") && !t.getDescription().startsWith("Budget increase:")))
                .filter(t -> t.getTxnDate() != null && !t.getTxnDate().isBefore(fromI) && t.getTxnDate().isBefore(toI))
                .map(Transaction::getAmount)
                .filter(a -> a != null)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private BudgetResponse toResponse(Budget b, Long userId) {
        BigDecimal spent = spentInPeriod(userId, b.getCategory(), b.getPeriodStart(), b.getPeriodEnd());
        double pct = b.getMonthlyLimit().signum() == 0 ? 0
                : spent.divide(b.getMonthlyLimit(), 4, RoundingMode.HALF_UP)
                        .multiply(BigDecimal.valueOf(100)).doubleValue();
        return BudgetResponse.builder()
                .id(b.getId()).category(b.getCategory()).description(b.getDescription())
                .monthlyLimit(b.getMonthlyLimit()).spentThisMonth(spent).percentageUsed(pct)
                .currency(b.getCurrency()).periodType(b.getPeriodType())
                .periodStart(b.getPeriodStart()).periodEnd(b.getPeriodEnd())
                .lastAlertedThreshold(b.getLastAlertedThreshold())
                .refunded(Boolean.TRUE.equals(b.getRefunded()))
                .updatedAt(b.getUpdatedAt()).build();
    }
}