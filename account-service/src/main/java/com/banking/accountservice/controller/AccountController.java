package com.banking.accountservice.controller;


import com.banking.accountservice.constant.AccountStatus;
import com.banking.accountservice.constant.AccountType;
import com.banking.accountservice.dto.*;
import com.banking.accountservice.service.AccountService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/accounts")
@RequiredArgsConstructor
public class AccountController {

    private final AccountService accountService;

    @PostMapping
    public ResponseEntity<AccountCreateResponse> createAccount(@Valid @RequestBody CreateAccountRequest request, @AuthenticationPrincipal Jwt jwt) {

        request.setCustomerId(getCustomerId(jwt));

        AccountCreateResponse response = accountService.createAccount(request);

        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping("/{accountId}")
    public ResponseEntity<AccountResponse> getAccountById(
            @PathVariable Long accountId, @AuthenticationPrincipal Jwt jwt) {
        return ResponseEntity.ok(accountService.getAccountById(accountId, getCustomerId(jwt)));
    }

    @GetMapping("/by-number/{accountNumber}")
    public ResponseEntity<AccountResponse> getByAccountNumber(
            @PathVariable String accountNumber, @AuthenticationPrincipal Jwt jwt) {
        return ResponseEntity.ok(accountService.getByAccountNumber(accountNumber, getCustomerId(jwt)));
    }
    @GetMapping("/operations/by-number/{accountNumber}")
    public ResponseEntity<AccountResponse> getByAccountNumbers(
            @PathVariable String accountNumber, @AuthenticationPrincipal Jwt jwt) {
        return ResponseEntity.ok(accountService.getByAccountNumber(accountNumber, getCustomerId(jwt)));
    }

    @GetMapping("/me")
    public ResponseEntity<List<AccountResponse>> getMyAccounts(@AuthenticationPrincipal Jwt jwt) {
        return ResponseEntity.ok(accountService.getMyAccounts(getCustomerId(jwt)));
    }

    @GetMapping("/me/customer-id")
    public ResponseEntity<java.util.Map<String, UUID>> getCurrentCustomerId(@AuthenticationPrincipal Jwt jwt) {
        return ResponseEntity.ok(java.util.Map.of("customerId", getCustomerId(jwt)));
    }

    @GetMapping("/customer/{customerId}")
    public ResponseEntity<List<AccountResponse>> getByCustomerId(@PathVariable UUID customerId) {

        return ResponseEntity.ok(accountService.getByCustomerId(customerId));
    }

    @GetMapping
    public ResponseEntity<Page<AccountResponse>> getAllAccounts(@RequestParam(required = false) AccountStatus status, @RequestParam(required = false) AccountType type,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "10") int size) {

        if (page < 0 || size < 1 || size > 100) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid page or size");
        }

        return ResponseEntity.ok(accountService.getAllAccounts(
                status, type, PageRequest.of(page, size)));
    }

    @PatchMapping("/{id}")
    public ResponseEntity<AccountResponse> updateAccount(@PathVariable Long id, @Valid @RequestBody UpdateAccountRequest request) {

        return ResponseEntity.ok(accountService.updateAccount(id, request));
    }


    @GetMapping("/{id}/balance")
    public ResponseEntity<BalanceResponse> getBalance(
            @PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        return ResponseEntity.ok(accountService.getBalance(id, getCustomerId(jwt)));
    }

    @PostMapping("/operations")
    public AccountOperationResponse postOperation(@Valid @RequestBody AccountOperationRequest request) {
        return accountService.postOperation(request);
    }

    @GetMapping("/operations/{reference}")
    public AccountOperationResponse getOperation(@PathVariable String reference) {
        return accountService.getOperation(reference);
    }

    @DeleteMapping("/{accountId}")
    public ResponseEntity<Void> deleteAccount(@PathVariable Long accountId) {
        accountService.deleteAccount(accountId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/getAccountNumbers")
    public ResponseEntity<List<AccountNumberResponse>> getAccountNumbers(@AuthenticationPrincipal Jwt jwt) {
        UUID customerId=getCustomerId(jwt);

        return ResponseEntity.ok(accountService.getAccountNumbers(customerId));
    }

    @GetMapping("/transfer-target/{reference}")
    public ResponseEntity<AccountNumberResponse> getTransferTarget(@PathVariable String reference) {
        return ResponseEntity.ok(accountService.getTransferTarget(reference));
    }

    private UUID getCustomerId(Jwt jwt) {
        String customerIdClaim = jwt.getClaimAsString("customer_id");
        try {
            return UUID.fromString(customerIdClaim);
        } catch (IllegalArgumentException | NullPointerException ex) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED,
                    "Access token is missing a valid customer_id claim", ex);
        }
    }
}
