package com.banking.accountservice.dto;

import com.banking.accountservice.constant.AccountStatus;
import com.banking.accountservice.constant.AccountType;

import java.math.BigDecimal;
import java.util.UUID;
import java.time.LocalDateTime;

public record AccountCreateResponse(
        Long id,
        UUID customerId,
        String accountNumber,
        AccountType accountType,
        BigDecimal balance,
        String currency,
        AccountStatus accountStatus,
        LocalDateTime createdAt,
        LocalDateTime updatedAt,
        Long branchId
        ) {
}
