package com.example.transaction_service.repository;

import com.example.transaction_service.entity.TransactionOutbox;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface OutboxRepository extends JpaRepository<TransactionOutbox,UUID> {

    @Query(value = """
            SELECT *
            FROM transaction_outbox
            WHERE status = 'PENDING'
              AND next_retry_at <= :now
            ORDER BY created_at, id
            LIMIT 100
            FOR UPDATE SKIP LOCKED
            """, nativeQuery = true)
    List<TransactionOutbox> lockNextPendingBatch(
            @Param("now") Instant now
    );
}
