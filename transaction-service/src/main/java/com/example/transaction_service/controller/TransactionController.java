package com.example.transaction_service.controller;

import com.example.transaction_service.constants.Status;
import com.example.transaction_service.constants.Type;
import com.example.transaction_service.dto.*;
import com.example.transaction_service.entity.TransactionRecord;
import com.example.transaction_service.mapper.TransactionMapper;
import com.example.transaction_service.service.TransactionService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("/transactions")
public class TransactionController {

    private final TransactionService service;
    private final TransactionMapper mapper;


    public TransactionController(TransactionService service, TransactionMapper mapper) {
        this.service = service;
        this.mapper = mapper;

    }

    @PostMapping("/deposit")
    public ResponseEntity<TransactionResponse> deposit(@RequestHeader("Idempotency-Key") String key,
                                                       @Valid @RequestBody DepositRequest request,
                                                       @AuthenticationPrincipal Jwt jwt) {

        return created(service.create(Type.DEPOSIT, null, String.valueOf(request.accountId()),
                request.amount(), request.currency(), key, customerId(jwt), jwt));
    }

    @PostMapping("/withdrawal")
    public ResponseEntity<TransactionResponse> withdrawal(@RequestHeader("Idempotency-Key") String key,
                                                          @Valid @RequestBody WithdrawalRequest request,
                                                          @AuthenticationPrincipal Jwt jwt) {
        return created(service.create(Type.WITHDRAWAL, request.accountId(), null,
                request.amount(), request.currency(), key, customerId(jwt), jwt));
    }

    @PostMapping("/transfer")
    public ResponseEntity<TransactionResponse> transfer(@RequestHeader("Idempotency-Key") String key,
                                                        @Valid @RequestBody TransferRequest request,
                                                        @AuthenticationPrincipal Jwt jwt) {
        return created(service.create(Type.TRANSFER, request.sourceAccount(), request.destinationAccount(),
                request.amount(), request.currency(), key, customerId(jwt), jwt));
    }

    @GetMapping("/{reference}")
    public TransactionResponse get(@PathVariable String reference) {
        return mapper.toResponse(service.get(reference));
    }

    @PostMapping("/{reference}/reconcile")
    public TransactionResponse reconcile(@PathVariable String reference) {
        return mapper.toResponse(service.reconcile(reference));
    }

    private ResponseEntity<TransactionResponse> created(TransactionRecord record) {

        return ResponseEntity
                .created(URI.create("/transactions/" + record.getReference()))
                .body(mapper.toResponse(record));
    }

    private Long customerId(Jwt jwt) {
        try {
            long customerId = Long.parseLong(jwt.getClaimAsString("customer_id"));
            if (customerId > 0) {
                return customerId;
            }
        } catch (NumberFormatException | NullPointerException ignored) {
            // Report malformed or missing identity claims consistently as unauthorized.
        }
        throw new ResponseStatusException(HttpStatus.UNAUTHORIZED,
                "Access token is missing a valid customer_id claim");
    }

    @GetMapping("/getAll")
    public ResponseEntity<Page<TransactionResponse>> getAll(@AuthenticationPrincipal Jwt jwt, @RequestParam(required = false) String query, @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "10") int size,
                                                            @RequestParam(defaultValue = "createdAt") String sortBy, @RequestParam(defaultValue = "desc") String direction, @RequestParam(required = false) Status status, @RequestParam(required = false) Type type) {
        return ResponseEntity.ok(service.getAllTransactions(jwt, query, page, size, sortBy, direction, type, status));
    }

    @GetMapping("/recent/{accountId}")
    public ResponseEntity<List<TransactionResponse>> recentTransactionsWithId(@AuthenticationPrincipal Jwt jwt, @PathVariable Long accountId, @RequestParam(defaultValue = "5") int limit) {
        return ResponseEntity.ok(service.getRecentAccountTransactions(jwt, accountId, limit));
    }

    @GetMapping("/recent/getAll")
    public ResponseEntity<List<TransactionResponse>> recentTransactionWithoutId(@AuthenticationPrincipal Jwt jwt, @RequestParam(defaultValue = "5") int limit) {
        return ResponseEntity.ok(service.getRecentTransactionWithoutId(jwt, limit));
    }

    @GetMapping("/current-month-summary")
    public ResponseEntity<SummaryResponse> currentMonthSummary(@AuthenticationPrincipal Jwt jwt) {
        return ResponseEntity.ok(service.getSummary(jwt));
    }

    @GetMapping("/analytics/monthly")
    public ResponseEntity<List<MonthlyTransactionResponse>> monthlySummary(@AuthenticationPrincipal Jwt jwt) {
        return ResponseEntity.ok(service.getMonthlyAnalytics(jwt));
    }
    @GetMapping("/overview")
    public ResponseEntity<TransactionOverviewResponse> overview(@AuthenticationPrincipal Jwt jwt) {
        return ResponseEntity.ok(service.getTransactionOverview(jwt));
    }
}
