package com.khmerrex.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.khmerrex.entity.FinancialReport;

public interface FinancialReportRepository extends JpaRepository<FinancialReport, Long> {
    List<FinancialReport> findByUserIdOrderByGeneratedAtDesc(Long userId);
    Optional<FinancialReport> findByIdAndUserId(Long id, Long userId);
}