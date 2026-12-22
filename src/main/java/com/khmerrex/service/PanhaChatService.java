package com.khmerrex.service;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestClient;

import com.khmerrex.dto.BudgetDtos.BudgetResponse;
import com.khmerrex.dto.ChatDtos.ChatFeedbackRequest;
import com.khmerrex.dto.ChatDtos.ChatMessageRequest;
import com.khmerrex.dto.ChatDtos.ChatMessageResponse;
import com.khmerrex.dto.ChatDtos.ChatMessageView;
import com.khmerrex.dto.ChatDtos.ConversationSummary;
import com.khmerrex.dto.ChatDtos.SourceRef;
import com.khmerrex.dto.GoalDtos.GoalResponse;
import com.khmerrex.dto.PasswordStatusResponse;
import com.khmerrex.entity.Card;
import com.khmerrex.entity.ChatConversation;
import com.khmerrex.entity.ChatFeedback;
import com.khmerrex.entity.ChatMessage;
import com.khmerrex.entity.Transaction;
import com.khmerrex.entity.User;
import com.khmerrex.exception.ApiException;
import com.khmerrex.repository.CardRepository;
import com.khmerrex.repository.ChatConversationRepository;
import com.khmerrex.repository.ChatFeedbackRepository;
import com.khmerrex.repository.ChatMessageRepository;
import com.khmerrex.repository.TransactionRepository;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.RequiredArgsConstructor;
import lombok.Setter;

@Service
@RequiredArgsConstructor
public class PanhaChatService {

    private final ChatConversationRepository convRepo;
    private final ChatMessageRepository msgRepo;
    private final ChatFeedbackRepository feedbackRepo;
    private final CardService cardService;
    private final CardRepository cardRepo;
    private final TransactionRepository txRepo;
    private final GoalService goalService;
    private final BudgetService budgetService;
    private final AuthService authService;

    @Value("${khmerrex.ai.url:http://127.0.0.1:8001}")
    private String aiBaseUrl;

    private static final ZoneId ZONE = ZoneId.of("Asia/Phnom_Penh");
    private static final DateTimeFormatter DT_FMT =
            DateTimeFormatter.ofPattern("dd MMM yyyy HH:mm").withZone(ZONE);

    @Getter @Setter @NoArgsConstructor
    public static class PySource {
        private String title;
        private String category;
    }

    @Getter @Setter @NoArgsConstructor
    public static class PyAnswerRes {
        private String answer;
        private String language;
        private List<PySource> sources;
        private boolean escalationRequired;
    }

    private RestClient createHttp1Client() {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(10_000);
        factory.setReadTimeout(90_000); // allow time for local Ollama inference
        return RestClient.builder()
                .requestFactory(factory)
                .baseUrl(aiBaseUrl)
                .build();
    }

    @Transactional
    public ChatMessageResponse sendMessage(String username, ChatMessageRequest req) {
        User user = cardService.requireUser(username);
        String cleanMsg = req.getMessage().trim();
        String lang = (req.getLanguage() == null || req.getLanguage().isBlank())
                ? "auto"
                : req.getLanguage().trim().toLowerCase();

        ChatConversation conv;
        if (req.getConversationId() != null) {
            conv = convRepo.findByIdAndUserId(req.getConversationId(), user.getId())
                    .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Conversation not found"));
        } else {
            String title = cleanMsg.length() > 48 ? cleanMsg.substring(0, 48) + "..." : cleanMsg;
            conv = convRepo.save(ChatConversation.builder()
                    .userId(user.getId())
                    .title(title)
                    .language(lang)
                    .status("ACTIVE")
                    .build());
        }

        List<Map<String, String>> recentHistory = msgRepo
                .findByConversationIdOrderByCreatedAtAsc(conv.getId())
                .stream()
                .map(m -> Map.of(
                        "sender", m.getSender() != null ? m.getSender() : "USER",
                        "message", m.getMessage() != null ? m.getMessage() : ""))
                .toList();
        if (recentHistory.size() > 6) {
            recentHistory = recentHistory.subList(recentHistory.size() - 6, recentHistory.size());
        }

        msgRepo.save(ChatMessage.builder()
                .conversationId(conv.getId())
                .sender("USER")
                .message(cleanMsg)
                .language(lang)
                .build());

        String userContext = buildSanitizedUserContext(user);

        String aiAnswer;
        String resolvedLang = detectLang(cleanMsg, lang);
        List<SourceRef> sources = List.of();
        boolean escalation = false;
        boolean usedFallback = false;

        try {
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("question", cleanMsg);
            payload.put("language", lang);
            payload.put("userContext", userContext);
            payload.put("history", recentHistory);

            PyAnswerRes pyRes = createHttp1Client()
                    .post()
                    .uri("/answer")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(payload)
                    .retrieve()
                    .body(PyAnswerRes.class);

            if (pyRes == null || pyRes.getAnswer() == null || pyRes.getAnswer().isBlank()) {
                throw new IllegalStateException("Empty AI response");
            }
            aiAnswer = pyRes.getAnswer();
            resolvedLang = pyRes.getLanguage() != null ? pyRes.getLanguage() : resolvedLang;
            sources = pyRes.getSources() == null
                    ? List.of()
                    : pyRes.getSources().stream()
                            .map(s -> SourceRef.builder()
                                    .title(s.getTitle())
                                    .category(s.getCategory())
                                    .build())
                            .toList();
            escalation = pyRes.isEscalationRequired();
        } catch (Exception ex) {
            System.err.println("[PanhaChatService] AI service call failed: " + ex.getMessage());
            usedFallback = true;
            aiAnswer = buildOfflineFallback(resolvedLang, userContext);
            sources = List.of(SourceRef.builder()
                    .title("Local Account Context")
                    .category("Fallback")
                    .build());
        }

        String sourcesJoined = sources.stream()
                .map(SourceRef::getTitle)
                .distinct()
                .collect(Collectors.joining(", "));

        ChatMessage savedBot = msgRepo.save(ChatMessage.builder()
                .conversationId(conv.getId())
                .sender("BOT")
                .message(aiAnswer)
                .language(resolvedLang)
                .sourcesText(sourcesJoined)
                .escalationRequired(escalation)
                .build());

        conv.setUpdatedAt(Instant.now());
        conv.setLanguage(resolvedLang);
        convRepo.save(conv);

        return ChatMessageResponse.builder()
                .conversationId(conv.getId())
                .messageId(savedBot.getId())
                .answer(aiAnswer)
                .language(resolvedLang)
                .sources(sources)
                .escalationRequired(escalation)
                .usedFallback(usedFallback)
                .createdAt(savedBot.getCreatedAt())
                .build();
    }

    @Transactional(readOnly = true)
    public List<ConversationSummary> listConversations(String username) {
        User user = cardService.requireUser(username);
        return convRepo.findByUserIdAndStatusOrderByUpdatedAtDesc(user.getId(), "ACTIVE")
                .stream()
                .map(c -> ConversationSummary.builder()
                        .id(c.getId())
                        .title(c.getTitle())
                        .language(c.getLanguage())
                        .updatedAt(c.getUpdatedAt())
                        .build())
                .toList();
    }

    @Transactional(readOnly = true)
    public List<ChatMessageView> getMessages(String username, Long conversationId) {
        User user = cardService.requireUser(username);
        convRepo.findByIdAndUserId(conversationId, user.getId())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Conversation not found"));

        return msgRepo.findByConversationIdOrderByCreatedAtAsc(conversationId)
                .stream()
                .map(m -> ChatMessageView.builder()
                        .id(m.getId())
                        .sender(m.getSender())
                        .message(m.getMessage())
                        .language(m.getLanguage())
                        .sources(m.getSourcesText() == null || m.getSourcesText().isBlank()
                                ? List.of()
                                : Arrays.stream(m.getSourcesText().split(","))
                                        .map(String::trim)
                                        .filter(s -> !s.isEmpty())
                                        .toList())
                        .escalationRequired(m.isEscalationRequired())
                        .createdAt(m.getCreatedAt())
                        .build())
                .toList();
    }

    @Transactional
    public void archiveConversation(String username, Long conversationId) {
        User user = cardService.requireUser(username);
        ChatConversation conv = convRepo.findByIdAndUserId(conversationId, user.getId())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Conversation not found"));
        conv.setStatus("ARCHIVED");
        convRepo.save(conv);
    }

    @Transactional
    public Map<String, Object> submitFeedback(String username, ChatFeedbackRequest req) {
        User user = cardService.requireUser(username);
        feedbackRepo.save(ChatFeedback.builder()
                .userId(user.getId())
                .messageId(req.getMessageId())
                .helpful(req.isHelpful())
                .note(req.getNote())
                .build());
        return Map.of("status", "saved");
    }

    private String buildSanitizedUserContext(User user) {
        StringBuilder sb = new StringBuilder();
        sb.append("Customer Name: ").append(user.getFullName())
          .append(" (@").append(user.getUsername()).append(")\n");

        List<Card> cards = cardRepo.findByUserIdAndStatus(user.getId(), "ACTIVE");
        if (cards.isEmpty()) {
            sb.append("Main Card: Not created yet.\n");
        } else {
            Card c = cards.get(0);
            String num = c.getCardNumber();
            String last4 = num.length() > 4 ? num.substring(num.length() - 4) : num;
            sb.append(String.format("Main Card: %s (**** %s, Mode: %s) | Available Balance: %s %.2f\n",
                    c.getName(), last4, c.getCardType(), c.getCurrency(), c.getBalance()));
        }

        List<GoalResponse> goals = goalService.list(user.getUsername()).stream()
                .filter(g -> !"CANCELLED".equalsIgnoreCase(g.getStatus()))
                .toList();
        BigDecimal savedInGoals = goals.stream()
                .filter(g -> "ACTIVE".equals(g.getStatus())
                        || ("COMPLETED".equals(g.getStatus()) && !g.isReturnedToWallet()))
                .map(GoalResponse::getCurrentAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        sb.append(String.format("Saving Goals (%d total, Frozen Saved in Goals: $%.2f):\n",
                goals.size(), savedInGoals));
        for (GoalResponse g : goals) {
            String state = g.isReturnedToWallet() ? "COMPLETED & RETURNED TO WALLET" : g.getStatus();
            sb.append(String.format("  - %s: %.2f / %.2f %s (%s)\n",
                    g.getName(), g.getCurrentAmount(), g.getTargetAmount(), g.getCurrency(), state));
        }

        List<BudgetResponse> budgets = budgetService.list(user.getUsername());
        sb.append(String.format("Budgets (%d):\n", budgets.size()));
        for (BudgetResponse b : budgets.stream().limit(5).toList()) {
            sb.append(String.format("  - %s (%s: %s to %s): Spent %.2f / Limit %.2f %s%s\n",
                    b.getCategory(), b.getPeriodType(), b.getPeriodStart(), b.getPeriodEnd(),
                    b.getSpentThisMonth(), b.getMonthlyLimit(), b.getCurrency(),
                    b.isRefunded() ? " [ENDED]" : ""));
        }

        List<Transaction> txs = txRepo.findByUserIdOrderByTxnDateDesc(user.getId())
                .stream().limit(8).toList();
        sb.append("Recent Transactions:\n");
        if (txs.isEmpty()) {
            sb.append("  - None yet.\n");
        } else {
            for (Transaction t : txs) {
                sb.append(String.format("  - [%s] %s | %s %.2f | %s | %s (%s)\n",
                        DT_FMT.format(t.getTxnDate()),
                        t.getType(),
                        t.getCurrency(),
                        t.getAmount(),
                        t.getCategory() != null ? t.getCategory() : "-",
                        t.getDescription() != null ? t.getDescription() : "-",
                        t.getStatus()));
            }
        }

        PasswordStatusResponse pwdStatus = authService.getPasswordStatus(user.getUsername());
        sb.append("Self Password Change Available Now: ").append(pwdStatus.isCanChange());
        if (!pwdStatus.isCanChange()) {
            sb.append(" (").append(pwdStatus.getDaysRemaining()).append(" days remaining)");
        }
        sb.append("\n");

        return sb.toString();
    }

    private String detectLang(String text, String requested) {
        if ("en".equals(requested) || "km".equals(requested)) return requested;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c >= '\u1780' && c <= '\u17FF') return "km";
        }
        return "en";
    }

    private String buildOfflineFallback(String lang, String userContext) {
        if ("km".equals(lang)) {
            return "ប្រព័ន្ធ Ollama AI កំពុងសម្រាកបណ្តោះអាសន្ន ប៉ុន្តែនេះជាទិន្នន័យគណនីបច្ចុប្បន្នរបស់អ្នក៖\n\n"
                    + userContext
                    + "\nសូមបើក Ollama និង Python AI Service (port 8001) ដើម្បីទទួលបានការឆ្លើយតប AI ពេញលេញ។";
        }
        return "Ollama AI service is currently unreachable, so here is your verified live account summary:\n\n"
                + userContext
                + "\nMake sure Ollama and the Python AI service (port 8001) are running for full AI answers.";
    }
}