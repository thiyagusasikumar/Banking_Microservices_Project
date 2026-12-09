package com.example.transaction_service.dto;

import java.math.BigDecimal;

public record MonthlyTransactionResponse(
        String month,
        BigDecimal income,
        BigDecimal expenses
) {
}
