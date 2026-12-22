package com.khmerrex.service;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import com.khmerrex.dto.AdminDtos.ActivityLogView;
import com.khmerrex.dto.AdminDtos.AdminCardView;
import com.khmerrex.dto.AdminDtos.AdminTxView;
import com.khmerrex.dto.AdminDtos.AdminUserView;
import com.khmerrex.dto.AdminDtos.DashboardBundle;
import com.khmerrex.dto.AdminDtos.DashboardStats;
import com.khmerrex.dto.AdminDtos.FundingRequestView;
import com.khmerrex.dto.AdminDtos.TimeSeriesPoint;
import com.khmerrex.entity.ActivityLog;
import com.khmerrex.entity.FundingRequest;
import com.khmerrex.entity.Transaction;
import com.khmerrex.entity.User;
import com.khmerrex.entity.UserProfile;
import com.khmerrex.entity.WalletLedger;
import com.khmerrex.exception.ApiException;
import com.khmerrex.repository.ActivityLogRepository;
import com.khmerrex.repository.CardRepository;
import com.khmerrex.repository.FundingRequestRepository;
import com.khmerrex.repository.TransactionRepository;
import com.khmerrex.repository.UserRepository;
import com.khmerrex.repository.WalletLedgerRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class AdminService {

    private final UserRepository userRepo;
    private final CardRepository cardRepo;
    private final TransactionRepository txRepo;
    private final WalletLedgerRepository ledgerRepo;   // <-- NEW
    private final ActivityLogRepository logRepo;
    private final FundingRequestRepository fundingRepo;
    private final NotificationService notificationService;
    private static final ZoneId ZONE = ZoneId.of("Asia/Phnom_Penh");

    // ---------- DASHBOARD ----------
    @Transactional(readOnly = true)
    public DashboardBundle dashboard() {
        var users = userRepo.findAll();
        var cards = cardRepo.findAll();
        var txs = txRepo.findAll();

        long active = users.stream().filter(u -> "ACTIVE".equals(u.getStatus())).count();
        long suspended = users.stream().filter(u -> "SUSPENDED".equals(u.getStatus())).count();
        long income = txs.stream().filter(t -> "INCOME".equals(t.getType())
                || "DEPOSIT".equals(t.getType())).count();
        long expense = txs.stream().filter(t -> "EXPENSE".equals(t.getType())
                || "WITHDRAWAL".equals(t.getType())
                || "PAYMENT".equals(t.getType())).count();
        BigDecimal incomeSum = txs.stream().filter(t -> "INCOME".equals(t.getType())
                || "DEPOSIT".equals(t.getType()))
                .map(Transaction::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal expenseSum = txs.stream().filter(t -> "EXPENSE".equals(t.getType())
                || "WITHDRAWAL".equals(t.getType())
                || "PAYMENT".equals(t.getType()))
                .map(Transaction::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
        long pendingFunding = fundingRepo.findAll().stream()
                .filter(f -> "PENDING".equals(f.getStatus())).count();

        DashboardStats stats = DashboardStats.builder()
                .totalUsers(users.size()).activeUsers(active).suspendedUsers(suspended)
                .totalCards(cards.size()).totalTransactions(txs.size())
                .incomeCount(income).expenseCount(expense)
                .totalIncome(incomeSum).totalExpense(expenseSum)
                .pendingFunding(pendingFunding)
                .build();

        return DashboardBundle.builder()
                .stats(stats)
                .userGrowth(userGrowth(users))
                .dailyTx(dailyTx(txs))
                .monthlyTx(monthlyTx(txs))
                .incomeSeries(monthlyIncomeExpense(txs, true))
                .expenseSeries(monthlyIncomeExpense(txs, false))
                .build();
    }

    private List<TimeSeriesPoint> userGrowth(List<User> users) {
        var now = YearMonth.now(ZONE);
        var fmt = DateTimeFormatter.ofPattern("yyyy-MM");
        Map<String, Long> m = new TreeMap<>();
        for (int i = 11; i >= 0; i--) m.put(now.minusMonths(i).format(fmt), 0L);
        for (User u : users) {
            String key = YearMonth.from(u.getCreatedAt().atZone(ZONE)).format(fmt);
            if (m.containsKey(key)) m.merge(key, 1L, Long::sum);
        }
        long running = 0;
        List<TimeSeriesPoint> out = new ArrayList<>();
        for (var e : m.entrySet()) {
            running += e.getValue();
            out.add(TimeSeriesPoint.builder().label(e.getKey()).count(running).build());
        }
        return out;
    }

    private List<TimeSeriesPoint> dailyTx(List<Transaction> txs) {
        var today = LocalDate.now(ZONE);
        var fmt = DateTimeFormatter.ofPattern("yyyy-MM-dd");
        Map<String, Long> m = new TreeMap<>();
        for (int i = 29; i >= 0; i--) m.put(today.minusDays(i).format(fmt), 0L);
        for (Transaction t : txs) {
            String key = t.getTxnDate().atZone(ZONE).toLocalDate().format(fmt);
            if (m.containsKey(key)) m.merge(key, 1L, Long::sum);
        }
        return m.entrySet().stream().map(e -> TimeSeriesPoint.builder()
                .label(e.getKey()).count(e.getValue()).build()).toList();
    }

    private List<TimeSeriesPoint> monthlyTx(List<Transaction> txs) {
        var now = YearMonth.now(ZONE);
        var fmt = DateTimeFormatter.ofPattern("yyyy-MM");
        Map<String, Long> m = new TreeMap<>();
        for (int i = 11; i >= 0; i--) m.put(now.minusMonths(i).format(fmt), 0L);
        for (Transaction t : txs) {
            String key = YearMonth.from(t.getTxnDate().atZone(ZONE)).format(fmt);
            if (m.containsKey(key)) m.merge(key, 1L, Long::sum);
        }
        return m.entrySet().stream().map(e -> TimeSeriesPoint.builder()
                .label(e.getKey()).count(e.getValue()).build()).toList();
    }

    private List<TimeSeriesPoint> monthlyIncomeExpense(List<Transaction> txs, boolean income) {
        var now = YearMonth.now(ZONE);
        var fmt = DateTimeFormatter.ofPattern("yyyy-MM");
        Map<String, BigDecimal> m = new TreeMap<>();
        for (int i = 11; i >= 0; i--) m.put(now.minusMonths(i).format(fmt), BigDecimal.ZERO);
        for (Transaction t : txs) {
            boolean isInc = "INCOME".equals(t.getType()) || "DEPOSIT".equals(t.getType());
            boolean isExp = "EXPENSE".equals(t.getType()) || "WITHDRAWAL".equals(t.getType())
                    || "PAYMENT".equals(t.getType());
            if (income && !isInc) continue;
            if (!income && !isExp) continue;
            String key = YearMonth.from(t.getTxnDate().atZone(ZONE)).format(fmt);
            if (m.containsKey(key)) m.merge(key, t.getAmount(), BigDecimal::add);
        }
        return m.entrySet().stream().map(e -> TimeSeriesPoint.builder()
                .label(e.getKey()).value(e.getValue()).build()).toList();
    }

    // ---------- USERS ----------
    @Transactional(readOnly = true)
    public List<AdminUserView> users() {
        return userRepo.findAll().stream().map(u -> {
            long cards = cardRepo.findAll().stream()
                    .filter(c -> c.getUser().getId().equals(u.getId())).count();
            long txs = txRepo.findAll().stream()
                    .filter(t -> t.getUser().getId().equals(u.getId())).count();

            UserProfile p = u.getProfile();
            String avatarUrl = null;
            if (p != null && p.getAvatarUrl() != null && !p.getAvatarUrl().isBlank()) {
                String raw = p.getAvatarUrl().trim();
                if (raw.contains("/uploads/")) {
                    String fname = raw.substring(raw.lastIndexOf("/uploads/") + "/uploads/".length());
                    raw = "/api/profile/avatars/" + fname;
                }
                if (raw.startsWith("/")) {
                    try {
                        avatarUrl = ServletUriComponentsBuilder
                                .fromCurrentContextPath().build().toUriString() + raw;
                    } catch (Exception ignored) {
                        avatarUrl = raw;
                    }
                } else {
                    avatarUrl = raw;
                }
            }

            return AdminUserView.builder()
                    .id(u.getId()).username(u.getUsername()).fullName(u.getFullName())
                    .email(u.getEmail()).phoneNumber(u.getPhoneNumber())
                    .status(u.getStatus()).enabled(u.isEnabled())
                    .failedAttempts(u.getFailedAttempts())
                    .createdAt(u.getCreatedAt())
                    .cardCount((int) cards).txnCount((int) txs)
                    .avatarUrl(avatarUrl)
                    .gender(p != null ? p.getGender() : null)
                    .placeOfBirth(p != null ? p.getPlaceOfBirth() : null)
                    .dateOfBirth(p != null ? p.getDateOfBirth() : null)
                    .occupation(p != null ? p.getOccupation() : null)
                    .identityCardNumber(p != null ? p.getIdentityCardNumber() : null)
                    .nationality(p != null ? p.getNationality() : null)
                    .address(p != null ? p.getAddress() : null)
                    .telegramUsername(p != null ? p.getTelegramUsername() : null)
                    .facebookUsername(p != null ? p.getFacebookUsername() : null)
                    .instagramUsername(p != null ? p.getInstagramUsername() : null)
                    .build();
        }).toList();
    }

    @Transactional
    public AdminUserView setStatus(String adminName, Long userId, String status) {
        User u = userRepo.findById(userId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "User not found"));
        String s = status.toUpperCase();
        if (!"ACTIVE".equals(s) && !"SUSPENDED".equals(s))
            throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid status");
        u.setStatus(s);
        u.setEnabled("ACTIVE".equals(s));
        userRepo.save(u);
        log(adminName, "USER_STATUS_CHANGED",
                "user=" + u.getUsername() + " -> " + s);
        notificationService.push(u, "SYSTEM", "Account " + s.toLowerCase(),
                "Your account has been " + s.toLowerCase() + " by an administrator.");
        return users().stream().filter(v -> v.getId().equals(userId)).findFirst().orElseThrow();
    }

    // ---------- CARDS ----------
    @Transactional(readOnly = true)
    public List<AdminCardView> cards() {
        return cardRepo.findAll().stream().map(c -> AdminCardView.builder()
                .id(c.getId()).name(c.getName()).cardNumber(c.getCardNumber())
                .cardType(c.getCardType()).balance(c.getBalance())
                .currency(c.getCurrency()).status(c.getStatus())
                .gradientTheme(c.getGradientTheme()).build()).toList();
    }

    // ---------- TRANSACTIONS ----------
    @Transactional(readOnly = true)
    public List<AdminTxView> transactions() {
        return txRepo.findAll().stream()
                .sorted((a, b) -> b.getTxnDate().compareTo(a.getTxnDate()))
                .map(t -> AdminTxView.builder()
                        .id(t.getId()).reference(t.getReference()).type(t.getType())
                        .amount(t.getAmount()).currency(t.getCurrency())
                        .status(t.getStatus())
                        .userName(t.getUser().getFullName())
                        .sourceCardName(t.getSourceCard() != null ? t.getSourceCard().getName() : null)
                        .destinationCardName(t.getDestinationCard() != null ? t.getDestinationCard().getName() : null)
                        .txnDate(t.getTxnDate()).build()).toList();
    }

    // ---------- ACTIVITY LOGS ----------
    @Transactional(readOnly = true)
    public List<ActivityLogView> activityLogs() {
        return logRepo.findAll().stream()
                .sorted((a, b) -> b.getCreatedAt().compareTo(a.getCreatedAt()))
                .map(l -> ActivityLogView.builder()
                        .id(l.getId()).actorType(l.getActorType()).actorName(l.getActorName())
                        .action(l.getAction()).detail(l.getDetail())
                        .ipAddress(l.getIpAddress()).createdAt(l.getCreatedAt()).build()).toList();
    }

    @Transactional
    public void log(String adminName, String action, String detail) {
        logRepo.save(ActivityLog.builder()
                .actorType("ADMIN").actorName(adminName)
                .action(action).detail(detail).build());
    }

    // ---------- FUNDING ----------
    @Transactional(readOnly = true)
    public List<FundingRequestView> fundingRequests() {
        return fundingRepo.findAll().stream()
                .sorted((a, b) -> b.getCreatedAt().compareTo(a.getCreatedAt()))
                .map(f -> FundingRequestView.builder()
                        .id(f.getId()).userId(f.getUser().getId()).username(f.getUser().getUsername())
                        .cardId(f.getCard().getId()).cardName(f.getCard().getName())
                        .requestedAmount(f.getRequestedAmount())
                        .approvedAmount(f.getApprovedAmount())
                        .currency(f.getCurrency()).status(f.getStatus())
                        .reference(f.getReference()).note(f.getNote())
                        .createdAt(f.getCreatedAt()).processedAt(f.getProcessedAt())
                        .build()).toList();
    }

    @Transactional
    public FundingRequestView decide(String adminName, Long id, boolean approve, String note) {
        FundingRequest f = fundingRepo.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Request not found"));
        if (!"PENDING".equals(f.getStatus()))
            throw new ApiException(HttpStatus.CONFLICT, "Already processed");

        f.setProcessedAt(Instant.now());
        f.setNote(note);

        if (approve) {
            var card = f.getCard();
            var user = f.getUser();

            // 1) Credit the card
            BigDecimal newBalance = card.getBalance().add(f.getRequestedAmount());
            card.setBalance(newBalance);
            cardRepo.save(card);

            // 2) Record a real DEPOSIT transaction so ledger/audit stays consistent
            Transaction tx = txRepo.save(Transaction.builder()
                    .reference("FUND-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase())
                    .clientTxnId("ADMIN-FUND-" + f.getId() + "-" + UUID.randomUUID())
                    .user(user)
                    .type("DEPOSIT")
                    .destinationCard(card)
                    .amount(f.getRequestedAmount())
                    .currency(f.getCurrency())
                    .category("Admin Funding")
                    .description("Funding approved by admin " + adminName)
                    .status("COMPLETED")
                    .txnDate(Instant.now())
                    .build());

            // 3) Record the matching ledger entry
            ledgerRepo.save(WalletLedger.builder()
                    .card(card)
                    .transaction(tx)
                    .delta(f.getRequestedAmount())
                    .balanceAfter(newBalance)
                    .reason("ADMIN_FUNDING")
                    .build());

            f.setApprovedAmount(f.getRequestedAmount());
            f.setStatus("APPROVED");
            fundingRepo.save(f);

            notificationService.push(user, "TRANSACTION", "Funding approved",
                    "Your wallet '" + card.getName() + "' was credited "
                            + f.getCurrency() + " " + f.getRequestedAmount().toPlainString());
        } else {
            f.setStatus("REJECTED");
            fundingRepo.save(f);
            notificationService.push(f.getUser(), "SYSTEM", "Funding rejected",
                    "Your funding request was rejected" + (note != null ? ": " + note : ""));
        }

        log(adminName, "FUNDING_" + f.getStatus(), "request=" + f.getId()
                + " user=" + f.getUser().getUsername()
                + " amount=" + f.getRequestedAmount() + " " + f.getCurrency());

        return fundingRequests().stream()
                .filter(v -> v.getId().equals(id)).findFirst().orElseThrow();
    }
}