package com.khmerrex.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.khmerrex.dto.QrDtos.QrPaymentRequest;
import com.khmerrex.dto.QrDtos.WalletQrInfo;
import com.khmerrex.dto.QrDtos.WalletQrPayload;
import com.khmerrex.dto.TransactionDtos.TransactionResponse;
import com.khmerrex.entity.Card;
import com.khmerrex.entity.User;
import com.khmerrex.exception.ApiException;
import com.khmerrex.repository.CardRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class QrService {

    private static final BigDecimal KHR_PER_USD = new BigDecimal("4000");

    private final CardRepository cardRepo;
    private final CardService cardService;
    private final TransactionService txService;

    @Transactional(readOnly = true)
    public WalletQrPayload payloadFor(String username, Long cardId) {
        Card card = cardService.requireOwnedCard(username, cardId);
        return WalletQrPayload.builder()
                .qrToken(card.getQrToken())
                .deepLink("khmerrex://pay?token=" + card.getQrToken())
                .issuedAt(Instant.now())
                .build();
    }

    @Transactional(readOnly = true)
    public WalletQrInfo resolve(String qrToken) {
        Card card = cardRepo.findAll().stream()
                .filter(c -> c.getQrToken().equals(qrToken))
                .findFirst()
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Unknown QR code"));
        return toQrInfo(card);
    }

    @Transactional(readOnly = true)
    public WalletQrInfo resolveByCardId(Long cardId) {
        Card card = cardRepo.findById(cardId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Recipient card not found"));
        return toQrInfo(card);
    }

    @Transactional
    public TransactionResponse pay(String username, QrPaymentRequest req) {
        Card receiver = cardRepo.findAll().stream()
                .filter(c -> c.getQrToken().equals(req.getRecipientQrToken()))
                .findFirst()
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Recipient wallet not found"));

        if (!"ACTIVE".equalsIgnoreCase(receiver.getStatus())) {
            throw new ApiException(HttpStatus.CONFLICT, "Receiver wallet is not active");
        }
        if (receiver.getUser().getUsername().equals(username)) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "You cannot transfer to your own card");
        }

        Card sender = cardService.requireOwnedCard(username, req.getSourceCardId());
        if (!"ACTIVE".equalsIgnoreCase(sender.getStatus())) {
            throw new ApiException(HttpStatus.CONFLICT, "Sender wallet is not active");
        }

        if (req.getAmount() == null || req.getAmount().compareTo(BigDecimal.ZERO) <= 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Amount must be greater than zero");
        }

        String inputCur = normalizeCurrency(req.getCurrency());
        String senderCur = normalizeCurrency(sender.getCurrency());
        String receiverCur = normalizeCurrency(receiver.getCurrency());

        BigDecimal debitAmount = convertCurrency(req.getAmount(), inputCur, senderCur);
        BigDecimal creditAmount = convertCurrency(req.getAmount(), inputCur, receiverCur);

        if (debitAmount.compareTo(BigDecimal.ZERO) <= 0 || creditAmount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Amount is too small after currency conversion");
        }

        return txService.createQrPayment(
                username,
                sender,
                receiver,
                req.getClientTxnId(),
                debitAmount,
                creditAmount,
                req.getCategory(),
                req.getDescription()
        );
    }

    private String normalizeCurrency(String currency) {
        if (currency == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Currency is required");
        }
        String upper = currency.trim().toUpperCase();
        if (!"USD".equals(upper) && !"KHR".equals(upper)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Unsupported currency: " + currency);
        }
        return upper;
    }

    private BigDecimal convertCurrency(BigDecimal amount, String from, String to) {
        if (from.equalsIgnoreCase(to)) {
            return "KHR".equalsIgnoreCase(to)
                    ? amount.setScale(0, RoundingMode.HALF_UP)
                    : amount.setScale(2, RoundingMode.HALF_UP);
        }
        if ("KHR".equalsIgnoreCase(from) && "USD".equalsIgnoreCase(to)) {
            return amount.divide(KHR_PER_USD, 2, RoundingMode.HALF_UP);
        }
        if ("USD".equalsIgnoreCase(from) && "KHR".equalsIgnoreCase(to)) {
            return amount.multiply(KHR_PER_USD).setScale(0, RoundingMode.HALF_UP);
        }
        throw new ApiException(HttpStatus.BAD_REQUEST, "Unsupported currency conversion");
    }

    private WalletQrInfo toQrInfo(Card card) {
        if (!"ACTIVE".equalsIgnoreCase(card.getStatus())) {
            throw new ApiException(HttpStatus.CONFLICT, "Receiver wallet is not active");
        }
        User owner = card.getUser();
        String fullName = (owner.getFullName() != null && !owner.getFullName().isBlank())
                ? owner.getFullName().trim()
                : "Unknown";

        return WalletQrInfo.builder()
                .qrToken(card.getQrToken())
                .cardId(card.getId())
                .cardName(card.getName())
                .maskedCardNumber(mask(card.getCardNumber()))
                .ownerDisplayName(fullName)
                .currency(card.getCurrency())
                .cardType(card.getCardType())
                .build();
    }

    private String mask(String cardNumber) {
        if (cardNumber == null || cardNumber.length() <= 4) return cardNumber;
        String last4 = cardNumber.substring(cardNumber.length() - 4);
        return "•••• •••• •••• " + last4;
    }

    private String shortName(String fullName) {
        if (fullName == null || fullName.isBlank()) return "Unknown";
        String[] p = fullName.trim().split("\\s+");
        if (p.length == 1) return p[0];
        return p[0] + " " + p[p.length - 1].charAt(0) + ".";
    }
}