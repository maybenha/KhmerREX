package com.khmerrex.repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.khmerrex.entity.Budget;

public interface BudgetRepository extends JpaRepository<Budget, Long> {

    List<Budget> findByUserIdOrderByPeriodStartDesc(Long userId);

    @Query("""
        select b from Budget b
        where b.user.id = :userId
          and b.category = :category
          and b.periodType = :periodType
          and b.periodStart = :periodStart
    """)
    Optional<Budget> findExact(
        @Param("userId") Long userId,
        @Param("category") String category,
        @Param("periodType") String periodType,
        @Param("periodStart") LocalDate periodStart
    );

    @Query("""
        select b from Budget b
        where b.user.id = :userId
          and :date between b.periodStart and b.periodEnd
        order by b.periodStart desc
    """)
    List<Budget> findActiveOnDate(@Param("userId") Long userId, @Param("date") LocalDate date);
}