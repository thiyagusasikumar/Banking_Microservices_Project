package com.banking.accountservice.service;

import com.banking.accountservice.dto.BranchCreateRequest;
import com.banking.accountservice.dto.BranchResponse;

public interface BranchService {
    BranchResponse createBranch(BranchCreateRequest branchCreateRequest);
}
