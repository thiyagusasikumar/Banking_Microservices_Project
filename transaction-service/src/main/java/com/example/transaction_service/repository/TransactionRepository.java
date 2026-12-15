package com.example.transaction_service.repository;


import com.example.transaction_service.constants.Status;
import com.example.transaction_service.constants.Type;
import com.example.transaction_service.dto.MonthlyTransactionResponse;
import com.example.transaction_service.dto.SummaryResponse;
import com.example.transaction_service.dto.TransactionOverviewResponse;
import com.example.transaction_service.entity.TransactionRecord;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface TransactionRepository extends JpaRepository<TransactionRecord, UUID>, JpaSpecificationExecutor<TransactionRecord> {
    Optional<TransactionRecord> findByIdempotencyKey(String key);

    Optional<TransactionRecord> findByReference(String reference);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select t from TransactionRecord t where t.reference = :reference")
    Optional<TransactionRecord> findByReferenceForUpdate(@Param("reference") String reference);

    @Query("""
                SELECT t
                FROM TransactionRecord t
                WHERE t.sourceAccount = :accountId
                   OR t.destinationAccount = :accountId
                ORDER BY t.createdAt DESC
            """)
    List<TransactionRecord> findRecentTransactionsByAccountId(
            @Param("accountId") Long accountId,
            Pageable pageable
    );

    @Query("""
                SELECT t FROM TransactionRecord t
                WHERE t.sourceAccount IN :accountIds
                OR t.destinationAccount IN :accountIds
                ORDER BY t.createdAt DESC
            """)
    List<TransactionRecord> findRecentTransactionsByAccountIds(
            @Param("accountIds") List<Long> accountIds,
            Pageable pageable
    );


    @Query("""
            SELECT
                COALESCE(
                    SUM(CASE
                        WHEN type = 'DEPOSIT'
                        THEN amount ELSE 0
                    END), 0
                ) AS totalDeposits,
            
                COALESCE(
                    SUM(CASE
                        WHEN type IN ('WITHDRAWAL', 'TRANSFER')
                             AND sourceAccount IN (:accountIds)
                        THEN amount ELSE 0
                    END), 0
                ) AS totalExpenses,
            
                COUNT(*) AS totalTransactions
            
            FROM TransactionRecord
            
            WHERE (
                sourceAccount IN (:accountIds)
                OR destinationAccount IN (:accountIds)
            )
            AND status = 'COMPLETED'
            AND createdAt >= :startDate
            AND createdAt < :endDate
            """)
    SummaryResponse getSummaryByAccountId(@Param("accountIds") List<Long> accountIds, Instant startDate, Instant endDate);

    @Query("""
                SELECT new com.example.transaction_service.dto.MonthlyTransactionResponse(
                    cast(FUNCTION('TO_CHAR', t.createdAt, 'Mon') as String),
                    SUM(CASE
                        WHEN t.type = 'DEPOSIT' THEN t.amount
                        ELSE 0
                    END),
                    SUM(CASE
                        WHEN t.type IN ('WITHDRAWAL', 'TRANSFER') THEN t.amount
                        ELSE 0
                    END)
                )
                FROM TransactionRecord t
                WHERE (t.sourceAccount IN (:accountIds)
                            OR t.destinationAccount IN(:accountIds))
                  AND t.status = 'COMPLETED'
                  AND t.createdAt >= :startDate
                  AND t.createdAt < :endDate
                GROUP BY FUNCTION('TO_CHAR', t.createdAt, 'YYYY-MM'),
                         FUNCTION('TO_CHAR', t.createdAt, 'Mon')
                ORDER BY FUNCTION('TO_CHAR', t.createdAt, 'YYYY-MM')
            """)
    List<MonthlyTransactionResponse> getMonthlyAnalytics(List<Long> accountIds, Instant startDate, Instant endDate);



    @Query("""
        SELECT new com.example.transaction_service.dto.TransactionOverviewResponse(
            COALESCE(SUM(
                CASE WHEN t.type = :depositType
                     THEN t.amount ELSE 0 END
            ), 0),

            COALESCE(SUM(
                CASE WHEN t.type = :withdrawalType
                     THEN t.amount ELSE 0 END
            ), 0),

            COALESCE(SUM(
                CASE WHEN t.type = :transferType
                     THEN t.amount ELSE 0 END
            ), 0)
        )
        FROM TransactionRecord t
        WHERE
            (t.sourceAccount IN :accountNumbers
             OR t.destinationAccount IN :accountNumbers)
            AND t.status = :completedStatus
            AND t.createdAt >= :startDate
            AND t.createdAt < :endDate
        """)
    TransactionOverviewResponse getTransactionOverview(
            @Param("accountNumbers") List<Long> accountId,
            @Param("depositType") Type depositType,
            @Param("withdrawalType") Type withdrawalType,
            @Param("transferType") Type transferType,
            @Param("completedStatus") Status completedStatus,
            @Param("startDate") Instant startDate,
            @Param("endDate") Instant endDate
    );

}
