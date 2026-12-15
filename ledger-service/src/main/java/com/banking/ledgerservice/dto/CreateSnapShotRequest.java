package com.banking.ledgerservice.dto;

import java.time.LocalDate;

public record CreateSnapShotRequest(
    LocalDate date
) {
}
