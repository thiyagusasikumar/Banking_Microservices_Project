package com.example.beneficiaryservice.dto;

public record BeneficiaryRequest(
        String beneficiaryName,
        String accountNumber,
        String ifscCode,
        String bankName,
        String nickName
) {

}
