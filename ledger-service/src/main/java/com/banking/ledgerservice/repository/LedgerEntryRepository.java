package com.banking.ledgerservice.repository;

import com.banking.ledgerservice.entity.LedgerEntry;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface LedgerEntryRepository extends JpaRepository<LedgerEntry, Long> {

    boolean existsByTransactionId(UUID transactionId);

    List<LedgerEntry> findByAccountIdAndCreatedAtBeforeOrderByCreatedAtAsc(
            Long accountId, Instant createdAt);

    List<LedgerEntry> findByAccountIdAndCreatedAtGreaterThanEqualAndCreatedAtLessThanOrderByCreatedAtAsc(
            Long accountId, Instant startInclusive, Instant endExclusive);

    @Query("select distinct entry.accountId from LedgerEntry entry")
    List<Long> findDistinctAccountIds();

}
