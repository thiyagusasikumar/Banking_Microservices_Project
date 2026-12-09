package com.example.transaction_service.dto;

import java.math.BigDecimal;

public record SummaryResponse(
        BigDecimal totalDeposits,
        BigDecimal totalExpenses,
        Long totalTransactions
) {
}
