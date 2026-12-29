package com.banking.notificationservice.dto;

import java.math.BigDecimal;

import java.util.UUID;

public record TransactionEvent(
        String eventId,
        String eventType,
        UUID customerId,
        UUID receiverId,
        String transactionId,
        String status,
        BigDecimal amount,
        String currency
) {

}
