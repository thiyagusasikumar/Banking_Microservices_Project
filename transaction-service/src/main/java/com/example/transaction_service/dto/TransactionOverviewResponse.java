package com.example.transaction_service.dto;

import java.math.BigDecimal;

public record TransactionOverviewResponse(
    BigDecimal totalDeposits,
    BigDecimal totalWithdrawals,
    BigDecimal totalTransfers

) {
}
