package com.khmerrex.service;

import java.time.Instant;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.khmerrex.dto.FinancialReportDtos.CategoryBreakdownItem;
import com.khmerrex.dto.FinancialReportDtos.ReportResponse;
import com.khmerrex.dto.FinancialReportDtos.ReportTxnEntryItem;
import com.khmerrex.dto.FinancialReportDtos.SaveReportRequest;
import com.khmerrex.entity.FinancialReport;
import com.khmerrex.entity.FinancialReport.ReportCategoryEmbeddable;
import com.khmerrex.entity.FinancialReport.ReportTxnEmbeddable;
import com.khmerrex.exception.ApiException;
import com.khmerrex.repository.FinancialReportRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class FinancialReportService {

    private final FinancialReportRepository repo;
    private final CardService cardService;

    @Transactional(readOnly = true)
    public List<ReportResponse> listMine(String username) {
        var user = cardService.requireUser(username);
        return repo.findByUserIdOrderByGeneratedAtDesc(user.getId())
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional
    public ReportResponse save(String username, SaveReportRequest req) {
        var user = cardService.requireUser(username);

        List<ReportCategoryEmbeddable> expCats = req.getExpenseCategories() == null
                ? List.of()
                : req.getExpenseCategories().stream()
                        .map(c -> ReportCategoryEmbeddable.builder()
                                .category(c.getCategory())
                                .amount(c.getAmount())
                                .percentage(c.getPercentage())
                                .build())
                        .toList();

        List<ReportCategoryEmbeddable> incCats = req.getIncomeCategories() == null
                ? List.of()
                : req.getIncomeCategories().stream()
                        .map(c -> ReportCategoryEmbeddable.builder()
                                .category(c.getCategory())
                                .amount(c.getAmount())
                                .percentage(c.getPercentage())
                                .build())
                        .toList();

        List<ReportTxnEmbeddable> txEntries = req.getTransactions() == null
                ? List.of()
                : req.getTransactions().stream()
                        .map(t -> ReportTxnEmbeddable.builder()
                                .txnDate(t.getDate())
                                .title(t.getTitle())
                                .category(t.getCategory())
                                .txnType(t.getType())
                                .amount(t.getAmount())
                                .isIncome(Boolean.TRUE.equals(t.getIsIncome()))
                                .build())
                        .toList();

        FinancialReport entity = FinancialReport.builder()
                .user(user)
                .fileName(req.getFileName())
                .period(req.getPeriod().toUpperCase())
                .periodRangeLabel(req.getPeriodRangeLabel())
                .generatedAt(req.getGeneratedAt() != null ? req.getGeneratedAt() : Instant.now())
                .cardName(req.getCardName())
                .cardBalance(req.getCardBalance())
                .goalsFunded(req.getGoalsFunded())
                .budgetsAllocated(req.getBudgetsAllocated())
                .periodIncome(req.getPeriodIncome())
                .periodExpense(req.getPeriodExpense())
                .periodNet(req.getPeriodNet())
                .overallIncome(req.getOverallIncome())
                .overallExpense(req.getOverallExpense())
                .overallNet(req.getOverallNet())
                .periodTxnCount(req.getPeriodTxnCount())
                .overallTxnCount(req.getOverallTxnCount())
                .expenseCategories(expCats)
                .incomeCategories(incCats)
                .transactions(txEntries)
                .build();

        return toResponse(repo.save(entity));
    }

    @Transactional
    public void delete(String username, Long id) {
        var user = cardService.requireUser(username);
        FinancialReport report = repo.findByIdAndUserId(id, user.getId())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Report not found"));
        repo.delete(report);
    }

    private ReportResponse toResponse(FinancialReport r) {
        List<CategoryBreakdownItem> expCats = r.getExpenseCategories().stream()
                .map(c -> CategoryBreakdownItem.builder()
                        .category(c.getCategory())
                        .amount(c.getAmount())
                        .percentage(c.getPercentage())
                        .build())
                .toList();

        List<CategoryBreakdownItem> incCats = r.getIncomeCategories().stream()
                .map(c -> CategoryBreakdownItem.builder()
                        .category(c.getCategory())
                        .amount(c.getAmount())
                        .percentage(c.getPercentage())
                        .build())
                .toList();

        List<ReportTxnEntryItem> txEntries = r.getTransactions().stream()
                .map(t -> ReportTxnEntryItem.builder()
                        .date(t.getTxnDate())
                        .title(t.getTitle())
                        .category(t.getCategory())
                        .type(t.getTxnType())
                        .amount(t.getAmount())
                        .isIncome(Boolean.TRUE.equals(t.getIsIncome()))
                        .build())
                .toList();

        return ReportResponse.builder()
                .id(r.getId())
                .fileName(r.getFileName())
                .period(r.getPeriod())
                .periodRangeLabel(r.getPeriodRangeLabel())
                .generatedAt(r.getGeneratedAt())
                .cardName(r.getCardName())
                .cardBalance(r.getCardBalance())
                .goalsFunded(r.getGoalsFunded())
                .budgetsAllocated(r.getBudgetsAllocated())
                .periodIncome(r.getPeriodIncome())
                .periodExpense(r.getPeriodExpense())
                .periodNet(r.getPeriodNet())
                .overallIncome(r.getOverallIncome())
                .overallExpense(r.getOverallExpense())
                .overallNet(r.getOverallNet())
                .periodTxnCount(r.getPeriodTxnCount())
                .overallTxnCount(r.getOverallTxnCount())
                .expenseCategories(expCats)
                .incomeCategories(incCats)
                .transactions(txEntries)
                .build();
    }
}