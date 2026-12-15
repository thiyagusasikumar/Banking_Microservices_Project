package com.banking.ledgerservice.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

public record DailyBalanceSnapshotResponse(
        Long accountId,
        LocalDate date,
        BigDecimal openingBalance,
        BigDecimal totalCredits,
        BigDecimal totalDebits,
        BigDecimal closingBalance
) {
}
