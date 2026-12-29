package com.example.beneficiaryservice.dto;

import com.example.beneficiaryservice.constants.BeneficiaryStatus;

import java.time.Instant;

public record BeneficiaryResponse(
        Long id,
        String beneficiaryName,
        String accountNumber,
        String ifscCode,
        String bankName,
        String nickName,
        BeneficiaryStatus status,
        Instant createdAt
) {
}
