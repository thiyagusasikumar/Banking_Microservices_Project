package com.example.transaction_service.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record TransactionCompletedEvent(

        String eventId,

        UUID transactionId,

        String eventType,

        Long sourceAccountId,

        Long destinationAccountId,

        Long customerId,

        Long receiverId,

        String transactionType,

        String status,

        BigDecimal amount,

        String currency,

        Instant completedAt

) {
}
