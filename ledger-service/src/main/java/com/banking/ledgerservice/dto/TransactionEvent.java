package com.banking.ledgerservice.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import java.util.UUID;

public record TransactionEvent (
        String eventId,

        UUID transactionId,

        String eventType,

        Long sourceAccountId,

        Long destinationAccountId,

        UUID customerId,

        UUID receiverId,

        String transactionType,

        String status,

        BigDecimal amount,

        String currency,

        Instant completedAt
) {
}
