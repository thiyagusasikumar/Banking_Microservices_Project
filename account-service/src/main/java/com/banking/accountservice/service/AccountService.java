package com.banking.accountservice.service;


import com.banking.accountservice.constant.AccountStatus;
import com.banking.accountservice.constant.AccountType;
import com.banking.accountservice.dto.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.UUID;

public interface AccountService {

    AccountCreateResponse createAccount(CreateAccountRequest request);

    AccountResponse getAccountById(Long id, UUID customerId);

    AccountResponse getByAccountNumber(String accountNumber, UUID customerId);

    List<AccountResponse> getMyAccounts(UUID customerId);

    List<AccountResponse> getByCustomerId(UUID customerId);

    Page<AccountResponse> getAllAccounts(AccountStatus status, AccountType type, Pageable pageable);

    AccountResponse updateAccount(Long id, UpdateAccountRequest request);

    BalanceResponse getBalance(Long id, UUID customerId);

    void deleteAccount(Long id);

    AccountOperationResponse postOperation(AccountOperationRequest request);

    AccountOperationResponse getOperation(String reference);

    List<AccountNumberResponse> getAccountNumbers(UUID customerId);

    AccountNumberResponse getTransferTarget(String reference);
}
