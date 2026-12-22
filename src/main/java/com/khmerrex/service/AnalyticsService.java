package com.khmerrex.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.khmerrex.dto.AnalyticsDtos.AnalyticsBundle;
import com.khmerrex.dto.AnalyticsDtos.CategoryBreakdown;
import com.khmerrex.dto.AnalyticsDtos.GrowthPoint;
import com.khmerrex.dto.AnalyticsDtos.PeriodPoint;
import com.khmerrex.dto.AnalyticsDtos.Summary;
import com.khmerrex.entity.Card;
import com.khmerrex.entity.Transaction;
import com.khmerrex.repository.CardRepository;
import com.khmerrex.repository.TransactionRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class AnalyticsService {

    private final CardService cardService;
    private final CardRepository cardRepo;
    private final TransactionRepository txRepo;
    private static final ZoneId ZONE = ZoneId.of("Asia/Phnom_Penh");

    private boolean isGoalAllocation(Transaction t) {
        String cat = t.getCategory();
        if (cat == null) return false;
        String trimmed = cat.trim();
        return "Saving Goal".equalsIgnoreCase(trimmed)
                || "Goal Refund".equalsIgnoreCase(trimmed);
    }

    @Transactional(readOnly = true)
    public AnalyticsBundle bundle(String username) {
        var user = cardService.requireUser(username);
        var cards = cardRepo.findByUserIdAndStatus(user.getId(), "ACTIVE");
        var allTxs = txRepo.findByUserIdOrderByTxnDateDesc(user.getId());

        // Exclude Saving Goal / Goal Refund from Income & Expense analytics
        var analyticsTxs = allTxs.stream()
                .filter(t -> !isGoalAllocation(t))
                .toList();

        BigDecimal totalBalance = cards.stream()
                .map(Card::getBalance).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal totalIncome = analyticsTxs.stream()
                .filter(t -> "INCOME".equals(t.getType()) || "DEPOSIT".equals(t.getType()))
                .map(Transaction::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal totalExpense = analyticsTxs.stream()
                .filter(t -> "EXPENSE".equals(t.getType())
                        || "WITHDRAWAL".equals(t.getType())
                        || "PAYMENT".equals(t.getType()))
                .map(Transaction::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add);

        Summary summary = Summary.builder()
                .totalBalance(totalBalance)
                .totalIncome(totalIncome)
                .totalExpenses(totalExpense)
                .net(totalIncome.subtract(totalExpense))
                .activeCardCount(cards.size())
                .transactionCount(analyticsTxs.size())
                .build();

        return AnalyticsBundle.builder()
                .summary(summary)
                .daily(daily(analyticsTxs, 30))
                .monthly(monthly(analyticsTxs, 12))
                .yearly(yearly(analyticsTxs, 5))
                .expenseByCategory(byCategory(analyticsTxs, true))
                .incomeByCategory(byCategory(analyticsTxs, false))
                .walletGrowth(walletGrowth(allTxs, cards, 30))
                .build();
    }

    private List<PeriodPoint> daily(List<Transaction> txs, int days) {
        Map<String, BigDecimal[]> map = new TreeMap<>();
        DateTimeFormatter f = DateTimeFormatter.ofPattern("yyyy-MM-dd");
        LocalDate today = LocalDate.now(ZONE);
        for (int i = days - 1; i >= 0; i--) {
            LocalDate d = today.minusDays(i);
            map.put(d.format(f), new BigDecimal[]{BigDecimal.ZERO, BigDecimal.ZERO});
        }
        for (Transaction t : txs) {
            String key = t.getTxnDate().atZone(ZONE).toLocalDate().format(f);
            if (!map.containsKey(key)) continue;
            BigDecimal[] agg = map.get(key);
            if ("INCOME".equals(t.getType()) || "DEPOSIT".equals(t.getType()))
                agg[0] = agg[0].add(t.getAmount());
            else if ("EXPENSE".equals(t.getType()) || "WITHDRAWAL".equals(t.getType())
                    || "PAYMENT".equals(t.getType()))
                agg[1] = agg[1].add(t.getAmount());
        }
        return map.entrySet().stream().map(e -> PeriodPoint.builder()
                .label(e.getKey())
                .income(e.getValue()[0])
                .expense(e.getValue()[1])
                .net(e.getValue()[0].subtract(e.getValue()[1]))
                .build()).toList();
    }

    private List<PeriodPoint> monthly(List<Transaction> txs, int months) {
        Map<String, BigDecimal[]> map = new TreeMap<>();
        DateTimeFormatter f = DateTimeFormatter.ofPattern("yyyy-MM");
        var now = YearMonth.now(ZONE);
        for (int i = months - 1; i >= 0; i--) {
            map.put(now.minusMonths(i).format(f), new BigDecimal[]{BigDecimal.ZERO, BigDecimal.ZERO});
        }
        for (Transaction t : txs) {
            String key = YearMonth.from(t.getTxnDate().atZone(ZONE)).format(f);
            if (!map.containsKey(key)) continue;
            BigDecimal[] agg = map.get(key);
            if ("INCOME".equals(t.getType()) || "DEPOSIT".equals(t.getType()))
                agg[0] = agg[0].add(t.getAmount());
            else if ("EXPENSE".equals(t.getType()) || "WITHDRAWAL".equals(t.getType())
                    || "PAYMENT".equals(t.getType()))
                agg[1] = agg[1].add(t.getAmount());
        }
        return map.entrySet().stream().map(e -> PeriodPoint.builder()
                .label(e.getKey())
                .income(e.getValue()[0])
                .expense(e.getValue()[1])
                .net(e.getValue()[0].subtract(e.getValue()[1]))
                .build()).toList();
    }

    private List<PeriodPoint> yearly(List<Transaction> txs, int years) {
        Map<String, BigDecimal[]> map = new TreeMap<>();
        int cy = YearMonth.now(ZONE).getYear();
        for (int i = years - 1; i >= 0; i--)
            map.put(String.valueOf(cy - i), new BigDecimal[]{BigDecimal.ZERO, BigDecimal.ZERO});
        for (Transaction t : txs) {
            String key = String.valueOf(t.getTxnDate().atZone(ZONE).getYear());
            if (!map.containsKey(key)) continue;
            BigDecimal[] agg = map.get(key);
            if ("INCOME".equals(t.getType()) || "DEPOSIT".equals(t.getType()))
                agg[0] = agg[0].add(t.getAmount());
            else if ("EXPENSE".equals(t.getType()) || "WITHDRAWAL".equals(t.getType())
                    || "PAYMENT".equals(t.getType()))
                agg[1] = agg[1].add(t.getAmount());
        }
        return map.entrySet().stream().map(e -> PeriodPoint.builder()
                .label(e.getKey())
                .income(e.getValue()[0])
                .expense(e.getValue()[1])
                .net(e.getValue()[0].subtract(e.getValue()[1]))
                .build()).toList();
    }

    private List<CategoryBreakdown> byCategory(List<Transaction> txs, boolean expense) {
        Map<String, BigDecimal> totals = new HashMap<>();
        for (Transaction t : txs) {
            boolean isExp = "EXPENSE".equals(t.getType()) || "WITHDRAWAL".equals(t.getType()) || "PAYMENT".equals(t.getType());
            boolean isInc = "INCOME".equals(t.getType()) || "DEPOSIT".equals(t.getType());
            if (expense && !isExp) continue;
            if (!expense && !isInc) continue;
            String key = (t.getCategory() == null || t.getCategory().isBlank()) ? "Other" : t.getCategory();
            totals.merge(key, t.getAmount(), BigDecimal::add);
        }
        BigDecimal sum = totals.values().stream().reduce(BigDecimal.ZERO, BigDecimal::add);
        if (sum.signum() == 0) return List.of();
        return totals.entrySet().stream()
                .sorted((a, b) -> b.getValue().compareTo(a.getValue()))
                .map(e -> CategoryBreakdown.builder()
                        .category(e.getKey())
                        .amount(e.getValue())
                        .percentage(e.getValue().divide(sum, 4, RoundingMode.HALF_UP)
                                .multiply(BigDecimal.valueOf(100)).doubleValue())
                        .build())
                .toList();
    }

    private List<GrowthPoint> walletGrowth(List<Transaction> txs, List<Card> cards, int days) {
        BigDecimal total = cards.stream().map(Card::getBalance).reduce(BigDecimal.ZERO, BigDecimal::add);
        DateTimeFormatter f = DateTimeFormatter.ofPattern("yyyy-MM-dd");
        Map<String, BigDecimal> points = new TreeMap<>();
        LocalDate today = LocalDate.now(ZONE);
        BigDecimal running = total;
        for (int i = 0; i < days; i++) {
            LocalDate d = today.minusDays(i);
            points.put(d.format(f), running);
            for (Transaction t : txs) {
                LocalDate td = t.getTxnDate().atZone(ZONE).toLocalDate();
                if (td.equals(d)) {
                    if ("INCOME".equals(t.getType()) || "DEPOSIT".equals(t.getType()))
                        running = running.subtract(t.getAmount());
                    else if ("EXPENSE".equals(t.getType()) || "WITHDRAWAL".equals(t.getType())
                            || "PAYMENT".equals(t.getType()))
                        running = running.add(t.getAmount());
                }
            }
        }
        return points.entrySet().stream()
                .map(e -> GrowthPoint.builder().label(e.getKey()).balance(e.getValue()).build())
                .toList();
    }
}