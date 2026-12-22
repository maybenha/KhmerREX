package com.khmerrex.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.khmerrex.dto.CardDtos.CardResponse;
import com.khmerrex.dto.CardDtos.CreateCardRequest;
import com.khmerrex.dto.CardDtos.UpdateCardRequest;
import com.khmerrex.entity.Card;
import com.khmerrex.entity.Transaction;
import com.khmerrex.entity.User;
import com.khmerrex.exception.ApiException;
import com.khmerrex.repository.CardRepository;
import com.khmerrex.repository.TransactionRepository;
import com.khmerrex.repository.UserRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class CardService {

    private static final ZoneId PHNOM_PENH_ZONE = ZoneId.of("Asia/Phnom_Penh");
    private static final BigDecimal KHR_PER_USD = new BigDecimal("4000");
    private static final BigDecimal MAX_DAILY_DEPOSIT_USD = new BigDecimal("10000");
    private static final BigDecimal MAX_DAILY_WITHDRAW_USD = new BigDecimal("5000");

    private final CardRepository cardRepository;
    private final UserRepository userRepository;
    private final TransactionRepository transactionRepository;
    private static final SecureRandom RAND = new SecureRandom();

    @Transactional
    public CardResponse create(String username, CreateCardRequest req) {
        User user = requireUser(username);

        List<Card> existing = cardRepository.findByUserIdAndStatus(user.getId(), "ACTIVE");
        if (!existing.isEmpty()) {
            throw new ApiException(HttpStatus.CONFLICT,
                    "Only one main card is allowed per user. Please edit your existing card.");
        }

        Instant now = Instant.now();

        Card card = Card.builder()
                .user(user)
                .name(req.getName())
                .cardNumber(generateCardNumber())
                .description(req.getDescription())
                .cardType(req.getCardType() != null ? req.getCardType() : "SAVING")
                .gradientTheme(req.getGradientTheme() != null ? req.getGradientTheme() : "OCEAN_BLUE")
                .currency(req.getCurrency() != null ? req.getCurrency() : "USD")
                .balance(req.getInitialBalance() != null ? req.getInitialBalance() : BigDecimal.ZERO)
                .qrToken(UUID.randomUUID().toString().replace("-", ""))
                .status("ACTIVE")
                .createdAt(now)
                .updatedAt(now)
                .build();

        return toResponse(cardRepository.save(card));
    }

    @Transactional(readOnly = true)
    public List<CardResponse> listMine(String username) {
        User user = requireUser(username);
        return cardRepository.findByUserIdAndStatus(user.getId(), "ACTIVE")
                .stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public CardResponse getOne(String username, Long cardId) {
        return toResponse(requireOwnedCard(username, cardId));
    }

    @Transactional
    public CardResponse update(String username, Long cardId, UpdateCardRequest req) {
        Card card = requireOwnedCard(username, cardId);
        if (req.getName() != null && !req.getName().isBlank()) card.setName(req.getName());
        if (req.getDescription() != null) card.setDescription(req.getDescription());
        if (req.getCardType() != null && !req.getCardType().isBlank()) card.setCardType(req.getCardType());
        if (req.getGradientTheme() != null && !req.getGradientTheme().isBlank()) card.setGradientTheme(req.getGradientTheme());
        return toResponse(cardRepository.save(card));
    }

    @Transactional
    public CardResponse archive(String username, Long cardId) {
        Card card = requireOwnedCard(username, cardId);
        if (card.getBalance().compareTo(BigDecimal.ZERO) != 0) {
            throw new ApiException(HttpStatus.CONFLICT,
                    "Cannot archive a card with non-zero balance");
        }
        card.setStatus("ARCHIVED");
        return toResponse(cardRepository.save(card));
    }

    @Transactional(readOnly = true)
    public BigDecimal balance(String username, Long cardId) {
        return requireOwnedCard(username, cardId).getBalance();
    }

    @Transactional
    public CardResponse fundCard(String username, Long cardId, BigDecimal amount) {
        Card card = requireOwnedCard(username, cardId);

        if (!"ACTIVE".equals(card.getStatus())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Card is not active");
        }
        if (amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Amount must be greater than zero");
        }

        validateDailyLimit(card.getUser(), "DEPOSIT", amount, card.getCurrency());

        card.setBalance(card.getBalance().add(amount));
        return toResponse(cardRepository.save(card));
    }

    @Transactional
    public CardResponse withdrawCard(String username, Long cardId, BigDecimal amount) {
        Card card = requireOwnedCard(username, cardId);

        if (!"ACTIVE".equals(card.getStatus())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Card is not active");
        }
        if (amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Amount must be greater than zero");
        }
        if (card.getBalance().compareTo(amount) < 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Insufficient balance");
        }

        validateDailyLimit(card.getUser(), "WITHDRAWAL", amount, card.getCurrency());

        card.setBalance(card.getBalance().subtract(amount));
        return toResponse(cardRepository.save(card));
    }

    /**
     * Enforces max USD 10,000/day for DEPOSIT and max USD 5,000/day for WITHDRAWAL
     * within 00:00 - 23:59 Asia/Phnom_Penh time.
     */
    public void validateDailyLimit(User user, String type, BigDecimal amount, String currency) {
        if (!"DEPOSIT".equalsIgnoreCase(type) && !"WITHDRAWAL".equalsIgnoreCase(type)) {
            return;
        }

        boolean isWithdraw = "WITHDRAWAL".equalsIgnoreCase(type);
        BigDecimal maxDailyUsd = isWithdraw ? MAX_DAILY_WITHDRAW_USD : MAX_DAILY_DEPOSIT_USD;

        LocalDate ppToday = LocalDate.now(PHNOM_PENH_ZONE);
        Instant startOfDay = ppToday.atStartOfDay(PHNOM_PENH_ZONE).toInstant();
        Instant endOfDay = ppToday.plusDays(1).atStartOfDay(PHNOM_PENH_ZONE).toInstant();

        BigDecimal usedTodayUsd = BigDecimal.ZERO;
        List<Transaction> userTxns = transactionRepository.findByUserIdOrderByTxnDateDesc(user.getId());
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
            String action = isWithdraw ? "withdrawal" : "deposit";
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    String.format("Daily %s limit exceeded. Max $%,.2f/day (00:00–23:59 Phnom Penh). Remaining today: $%,.2f",
                            action, maxDailyUsd, remainingUsd)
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

    // ---- helpers ----
    public Card requireOwnedCard(String username, Long cardId) {
        Card card = cardRepository.findById(cardId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Card not found"));
        if (!card.getUser().getUsername().equals(username)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Not your card");
        }
        return card;
    }

    public User requireUser(String username) {
        return userRepository.findByUsername(username)
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "User not found"));
    }

    private String generateCardNumber() {
        String number;
        do {
            number = "KHRX" + (100000000L + (long) (RAND.nextDouble() * 899999999L));
        } while (cardRepository.existsByCardNumber(number));
        return number;
    }

    private CardResponse toResponse(Card c) {
        return CardResponse.builder()
                .id(c.getId())
                .userId(c.getUser().getId())
                .name(c.getName())
                .cardNumber(c.getCardNumber())
                .description(c.getDescription())
                .cardType(c.getCardType())
                .balance(c.getBalance())
                .currency(c.getCurrency())
                .gradientTheme(c.getGradientTheme())
                .status(c.getStatus())
                .qrToken(c.getQrToken())
                .createdAt(c.getCreatedAt())
                .updatedAt(c.getUpdatedAt())
                .build();
    }
}