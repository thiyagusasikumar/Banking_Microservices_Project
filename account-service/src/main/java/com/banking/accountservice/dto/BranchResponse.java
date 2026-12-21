package com.banking.accountservice.dto;


import com.banking.accountservice.constant.BranchStatus;
import lombok.Builder;
import org.springframework.stereotype.Component;

import java.time.Instant;

@Builder
public record BranchResponse(
        Long id,
        String branchCode,
        String branchName,
        String ifscCode,
        String addressLine1,
        String addressLine2,
        String city,
        String state,
        String district,
        String pincode,
        String phoneNumber,
        String email,
        BranchStatus status,
        Instant createdAt,
        Instant updatedAt
) {
}
