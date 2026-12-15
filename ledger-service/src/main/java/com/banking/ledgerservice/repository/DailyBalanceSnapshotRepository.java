package com.banking.ledgerservice.repository;

import com.banking.ledgerservice.entity.DailyBalanceSnapshot;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface DailyBalanceSnapshotRepository extends JpaRepository<DailyBalanceSnapshot, Long> {

    Optional<DailyBalanceSnapshot> findByAccountIdAndSnapshotDate(Long accountId, LocalDate snapshotDate);

    List<DailyBalanceSnapshot> findByAccountIdAndSnapshotDateBetweenOrderBySnapshotDateAsc(
            Long accountId, LocalDate startDate, LocalDate endDate);
}
