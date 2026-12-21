package com.banking.accountservice.service;


import com.banking.accountservice.constant.AccountStatus;
import com.banking.accountservice.constant.AccountType;
import com.banking.accountservice.dto.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface AccountService {

    AccountCreateResponse createAccount(CreateAccountRequest request);

    AccountResponse getAccountById(Long id, Long customerId);

    AccountResponse getByAccountNumber(String accountNumber, Long customerId);

    List<AccountResponse> getMyAccounts(Long customerId);

    List<AccountResponse> getByCustomerId(Long customerId);

    Page<AccountResponse> getAllAccounts(AccountStatus status, AccountType type, Pageable pageable);

    AccountResponse updateAccount(Long id, UpdateAccountRequest request);

    BalanceResponse getBalance(Long id, Long customerId);

    void deleteAccount(Long id);

    AccountOperationResponse postOperation(AccountOperationRequest request);

    AccountOperationResponse getOperation(String reference);

    List<AccountNumberResponse> getAccountNumbers(Long customerId);

    AccountNumberResponse getTransferTarget(String reference);
}
