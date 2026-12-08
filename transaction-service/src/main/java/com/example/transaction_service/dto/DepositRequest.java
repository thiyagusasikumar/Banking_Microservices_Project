package com.example.transaction_service.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;

public record DepositRequest(@NotNull @Positive Long accountId,
                             @NotNull BigDecimal amount,
                             @NotNull @Pattern(regexp = "[A-Za-z]{3}") String currency) {
}
