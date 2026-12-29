package com.banking.notificationservice.dto;

import java.time.Instant;

import java.util.UUID;

public record AccountEvent(
        String eventId,
        String eventType,
        UUID customerId,
        Long accountId,
        String accountNumber,
        String accountType,
        Instant occurredAt
) {
}


