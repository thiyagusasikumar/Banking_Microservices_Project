package com.banking.notificationservice.dto;

import java.time.Instant;
import java.util.UUID;

public record AuthEvent(
        String eventId,
        String eventType,
        UUID customerId,
        String customerName,
        String email,
        Instant occurredAt
) {
}
