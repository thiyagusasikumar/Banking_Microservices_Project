package com.banking.accountservice.dto;

import com.banking.accountservice.constant.BranchStatus;

public record BranchCreateRequest(
        String branchCode,
        String branchName,
        String addressLine1,
        String addressLine2,
        String city,
        String state,
        String district,
        String pincode,
        String phoneNumber,
        String email
) {
}
