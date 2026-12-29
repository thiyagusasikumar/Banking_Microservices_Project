package com.example.transaction_service.service;

import com.example.transaction_service.constants.Direction;
import com.example.transaction_service.dto.*;
import com.example.transaction_service.specifications.TransactionSpecification;
import com.example.transaction_service.client.AccountServiceClient;
import com.example.transaction_service.constants.OutboxStatus;
import com.example.transaction_service.constants.Status;
import com.example.transaction_service.constants.Type;
import com.example.transaction_service.entity.TransactionOutbox;
import com.example.transaction_service.entity.TransactionRecord;
import com.example.transaction_service.exception.IdempotencyConflictException;
import com.example.transaction_service.mapper.TransactionMapper;
import com.example.transaction_service.repository.OutboxRepository;
import com.example.transaction_service.repository.TransactionRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class TransactionService {
    private static final Set<String> ALLOWED_SORT_FIELDS = Set.of(
            "createdAt",
            "updatedAt",
            "amount",
            "transactionReference",
            "status",
            "type"
    );

    private static final Set<String> SORT_DIRECTIONS = Set.of("asc", "desc");


    private final TransactionRepository transactions;
    private final TransactionTemplate transactionTemplate;
    private final AccountServiceClient accountServiceClient;
    private final TransactionMapper transactionMapper;
    private final OutboxRepository outboxRepository;
    private final ObjectMapper objectMapper;
    private final String ledgerTopic;
    private final String notificationTopic;

    public TransactionService(
            TransactionRepository transactions,
            TransactionTemplate transactionTemplate,
            AccountServiceClient accountServiceClient,
            TransactionMapper transactionMapper,
            OutboxRepository outboxRepository,
            ObjectMapper objectMapper,
            @Value("${app.kafka.topics.ledger-events:ledger-events}") String ledgerTopic,
            @Value("${app.kafka.topics.notification-events:transaction-events}") String notificationTopic) {
        this.transactions = transactions;
        this.transactionTemplate = transactionTemplate;
        this.accountServiceClient = accountServiceClient;
        this.transactionMapper = transactionMapper;
        this.outboxRepository = outboxRepository;
        this.objectMapper = objectMapper;
        this.ledgerTopic = ledgerTopic;
        this.notificationTopic = notificationTopic;
    }

    public TransactionRecord create(Type type, String source, String destination, BigDecimal amount,
                                    String currency, String key, UUID customerId, Jwt jwt) {
        validateRequest(type, amount, currency, key, customerId);
        List<AccountNumberResponse> customerAccounts = accountServiceClient.getMyAccountNumbers(jwt);
        if (customerAccounts == null) {
            throw new IllegalStateException("Account Service returned no account list");
        }
        String finalSource = resolveAccountReference(source, customerAccounts);
        String finalDestination = type == Type.TRANSFER
                ? resolveTransferTarget(destination, jwt)
                : resolveAccountReference(destination, customerAccounts);

        validateAccounts(type, finalSource, finalDestination);
        List<AccountNumberResponse> accountNumberResponse = accountServiceClient.getMyAccountNumbers(jwt);

        String finalCurrency = currency.trim().toUpperCase(Locale.ROOT);

        BigDecimal finalAmount = amount.setScale(2);

        TransactionRecord existing = transactions.findByIdempotencyKey(key).orElse(null);

        if (existing != null) {
            return sameRequest(existing, type, finalSource, finalDestination, finalAmount,
                    finalCurrency, customerId);
        }

        TransactionRecord pending = new TransactionRecord();
        pending.setId(UUID.randomUUID());
        pending.setReference(UUID.randomUUID().toString());
        pending.setType(type);
        pending.setSourceAccount(finalSource);
        pending.setDestinationAccount(finalDestination);
        pending.setCustomerId(customerId);
        pending.setAmount(finalAmount);
        pending.setCurrency(finalCurrency);
        pending.setStatus(Status.INITIATED);
        pending.setIdempotencyKey(key);
        Instant now = Instant.now();
        pending.setCreatedAt(now);
        pending.setUpdatedAt(now);
        Set<String> accountIds = accountNumberResponse.stream()
                .map(AccountNumberResponse::id)
                .filter(Objects::nonNull)
                .map(String::valueOf)
                .collect(Collectors.toSet());

        if (type == Type.TRANSFER) {
            if (accountIds.contains(finalSource)) {
                pending.setDirection(Direction.WITHDRAWAL);
            } else if (accountIds.contains(finalDestination)) {
                pending.setDirection(Direction.DEPOSIT);
            }
        } else if (type == Type.DEPOSIT || type == Type.WITHDRAWAL) {

            pending.setDirection(Direction.valueOf(type.name()));
        }

        try {
            transactionTemplate.execute(status -> transactions.saveAndFlush(pending));
        } catch (DataIntegrityViolationException ex) {
            TransactionRecord duplicate = transactions.findByIdempotencyKey(key).orElseThrow(() -> ex);
            return sameRequest(duplicate, type, finalSource, finalDestination, finalAmount,
                    finalCurrency, customerId);
        }

        // Each local commit is short. No transaction is held while waiting for HTTP.
        updateStatus(pending.getReference(), Status.PROCESSING, null);
        AccountOperationRequest operation = new AccountOperationRequest(pending.getReference(), type,
                parseAccount(finalSource), parseAccount(finalDestination), finalAmount, finalCurrency);
        try {
            return applyResponse(pending.getReference(), accountServiceClient.post(operation));
        } catch (RestClientException ex) {
            // The POST may have committed even when its response was lost. Query only; never re-post here.
            return reconcile(pending.getReference());
        }
    }

    public TransactionRecord get(String reference) {
        return transactions.findByReference(reference)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Transaction not found"));
    }

    private String resolveAccountReference(String reference, List<AccountNumberResponse> customerAccounts) {
        if (reference == null) {
            return null;
        }

        String normalized = reference.trim();
        boolean accountNumberReference = normalized.matches("(?i)ACC\\d+");
        Long requestedId = accountNumberReference ? null : parseAccount(normalized);
        AccountNumberResponse account = customerAccounts.stream()
                .filter(Objects::nonNull)
                .filter(candidate -> accountNumberReference
                        ? normalized.equalsIgnoreCase(candidate.accountNumber())
                        : requestedId.equals(candidate.id()))
                .findFirst()
                .orElseThrow(() -> new AccessDeniedException(
                        "You are not authorized to access this account"));
        if (account.id() == null) {
            throw new IllegalStateException("Account Service returned an account without an ID");
        }
        return account.id().toString();
    }

    private String resolveTransferTarget(String reference, Jwt jwt) {
        if (reference == null || reference.isBlank()) {
            throw badRequest("Destination account is required");
        }
        AccountNumberResponse account;
        try {
            account = accountServiceClient.getTransferTarget(reference.trim(), jwt);
        } catch (HttpClientErrorException.NotFound ex) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Destination account not found", ex);
        }
        if (account == null || account.id() == null || account.id() <= 0) {
            throw new IllegalStateException("Account Service returned an invalid transfer destination");
        }
        return account.id().toString();
    }

    public TransactionRecord reconcile(String reference) {
        TransactionRecord record = get(reference);
        if (terminal(record.getStatus())) {
            return record;
        }
        try {
            return applyResponse(reference, accountServiceClient.get(reference));
        } catch (HttpClientErrorException.NotFound ex) {
            // A prior POST could still be in flight. Absence is not proof that it is safe to post again.
            return updateStatus(reference, Status.PENDING_RECONCILIATION, "Posting not yet confirmed");
        } catch (RestClientException ex) {
            return updateStatus(reference, Status.PENDING_RECONCILIATION, "Account Service unavailable for reconciliation");
        }
    }

    private TransactionRecord applyResponse(String reference, AccountOperationResponse result) {
        if (result == null || !reference.equals(result.transactionReference()) || result.status() == null) {
            return updateStatus(reference, Status.PENDING_RECONCILIATION, "Invalid posting response");
        }
        return switch (result.status()) {
            case APPLIED -> updateStatus(reference, Status.COMPLETED, null);
            case REJECTED -> updateStatus(reference, Status.FAILED,
                    result.failureReason() == null ? "Account Service rejected the operation" : result.failureReason());
        };
    }

    private TransactionRecord updateStatus(String reference, Status newStatus, String reason) {
        return transactionTemplate.execute(status -> {
            TransactionRecord record = transactions.findByReferenceForUpdate(reference)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Transaction not found"));
            if (!terminal(record.getStatus())) {
                record.setStatus(newStatus);
                record.setFailureReason(reason);
                record.setUpdatedAt(Instant.now());
                if (newStatus == Status.COMPLETED) {
                    enqueueCompletedEvents(record);
                }
            }
            return record;
        });
    }

    private void enqueueCompletedEvents(TransactionRecord record) {
        saveOutboxEvent(record, ledgerTopic);
        saveOutboxEvent(record, notificationTopic);
    }

    private void saveOutboxEvent(
            TransactionRecord record,
            String topic) {
        try {
            String eventId = UUID.randomUUID().toString();
            TransactionCompletedEvent payload = new TransactionCompletedEvent(
                    eventId,
                    record.getId(),
                    notificationEventType(record.getType()),
                    parseAccount(record.getSourceAccount()),
                    parseAccount(record.getDestinationAccount()),
                    record.getCustomerId(),
                    null,
                    record.getType().name(),
                    Status.COMPLETED.name(),
                    record.getAmount(),
                    record.getCurrency(),
                    record.getUpdatedAt()
            );
            TransactionOutbox event = new TransactionOutbox();
            event.setEventId(eventId);
            event.setTransactionId(record.getId());
            event.setEventType(payload.eventType());
            event.setTopic(topic);
            event.setPayload(objectMapper.writeValueAsString(payload));
            event.setStatus(OutboxStatus.PENDING);
            event.setRetryCount(0);
            event.setNextRetryAt(Instant.now());
            outboxRepository.save(event);
        } catch (JacksonException exception) {
            throw new IllegalStateException("Could not serialize transaction completion event", exception);
        }
    }

    private String notificationEventType(Type type) {
        return switch (type) {
            case DEPOSIT -> "DEPOSIT";
            case WITHDRAWAL -> "WITHDRAWAL";
            case TRANSFER -> "TRANSACTION_COMPLETED";
        };
    }

    private boolean terminal(Status status) {
        return status == Status.COMPLETED || status == Status.FAILED;
    }

    private TransactionRecord sameRequest(TransactionRecord existing, Type type, String source,
                                          String destination, BigDecimal amount, String currency,
                                          UUID customerId) {
        boolean matches = existing.getType() == type
                && existing.getAmount().compareTo(amount) == 0
                && Objects.equals(existing.getSourceAccount(), source)
                && Objects.equals(existing.getDestinationAccount(), destination)
                && Objects.equals(existing.getCurrency(), currency)
                && Objects.equals(existing.getCustomerId(), customerId);
        if (!matches) {
            throw new IdempotencyConflictException("Idempotency-Key was already used with a different request");
        }
        return existing;
    }

    private void validateRequest(Type type, BigDecimal amount, String currency, String key, UUID customerId) {
        if (key == null || key.isBlank() || key.length() > 128) {
            throw badRequest("Idempotency-Key must have 1 to 128 characters");
        }
        if (customerId == null) {
            throw badRequest("Customer ID is required");
        }
        if (amount == null || amount.signum() <= 0 || amount.scale() > 2
                || amount.precision() - amount.scale() > 17) {
            throw badRequest("Amount must be positive with at most 17 integer and 2 decimal digits");
        }
        if (currency == null || currency.isBlank()) {
            throw badRequest("Currency is required");
        }
        try {
            Currency.getInstance(currency.trim().toUpperCase(Locale.ROOT));
        } catch (RuntimeException ex) {
            throw badRequest("Invalid currency");
        }
        if (type == null) {
            throw badRequest("Transaction type is required");
        }
    }

    private void validateAccounts(Type type, String source, String destination) {
        switch (type) {
            case DEPOSIT -> requireAccount(destination);
            case WITHDRAWAL -> requireAccount(source);
            case TRANSFER -> {
                Long sourceId = requireAccount(source);
                Long destinationId = requireAccount(destination);
                if (sourceId.equals(destinationId)) {
                    throw badRequest("Source and destination accounts must differ");
                }
            }
        }
    }

    private Long requireAccount(String accountId) {
        Long id = parseAccount(accountId);
        if (id == null || id <= 0) {
            throw badRequest("Account ID must be a positive number");
        }
        return id;
    }

    private Long parseAccount(String accountId) {
        if (accountId == null) {
            return null;
        }
        try {
            return Long.valueOf(accountId.trim());
        } catch (NumberFormatException ex) {
            throw badRequest("Account ID must be a positive number");
        }
    }

    private ResponseStatusException badRequest(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }

    public Page<TransactionResponse> getAllTransactions(
            Jwt jwt,
            String query,
            int page,
            int size,
            String sortBy,
            String direction,
            Type type,
            Status status) {

        if (jwt == null || jwt.getTokenValue().isBlank()) {
            throw new IllegalArgumentException("JWT token is missing");
        }


        if (page < 0) {
            throw new IllegalArgumentException(
                    "Page index cannot be negative"
            );
        }

        if (size < 1 || size > 100) {
            throw new IllegalArgumentException(
                    "Size must be between 1 and 100"
            );
        }

        if (sortBy == null ||
                !ALLOWED_SORT_FIELDS.contains(sortBy)) {

            throw new IllegalArgumentException(
                    "Invalid sort field"
            );
        }

        String normalDirection = direction == null
                ? "desc"
                : direction.trim().toLowerCase(Locale.ROOT);

        if (!SORT_DIRECTIONS.contains(normalDirection)) {
            throw new IllegalArgumentException(
                    "Sort direction must be either asc or desc"
            );
        }

        Sort sort = normalDirection.equals("asc")
                ? Sort.by(sortBy).ascending()
                : Sort.by(sortBy).descending();

        Pageable pageable = PageRequest.of(page, size, sort);

        List<AccountNumberResponse> accountNumberResponses = accountServiceClient.getMyAccountNumbers(jwt);

        List<Long> accountIds = accountNumberResponses.stream().map(AccountNumberResponse::id).toList();
        if (accountIds.isEmpty()) {
            return Page.empty(pageable);
        }
        Specification<TransactionRecord> specification = TransactionSpecification.filterTransactions(accountIds, query, type, status);

        return transactions.findAll(specification, pageable)
                .map(transactionMapper::toResponse);
    }

    public List<TransactionResponse> getRecentAccountTransactions(
            Jwt jwt,
            Long accountId,
            int limit) {

        if (limit < 1 || limit > 20) {
            throw new IllegalArgumentException("Invalid limit");
        }


        List<Long> accountIds = getAccountIds(jwt);

        if (!accountIds.contains(accountId)) {
            throw new AccessDeniedException(
                    "You are not authorized to access this account"
            );
        }

        Pageable pageable = PageRequest.of(
                0,
                limit,
                Sort.by(Sort.Direction.DESC, "createdAt")
        );

        return transactions
                .findRecentTransactionsByAccountId(accountId, pageable)
                .stream()
                .map(transactionMapper::toResponse)
                .toList();
    }

    public List<TransactionResponse> getRecentTransactionWithoutId(
            Jwt jwt, int limit) {

        if (limit <= 0 || limit > 50) {
            throw new IllegalArgumentException(
                    "Limit must be between 1 and 50"
            );
        }

        List<Long> accountIds = getAccountIds(jwt);

        if (accountIds.isEmpty()) {
            return Collections.emptyList();
        }

        Pageable pageable = PageRequest.of(
                0,
                limit,
                Sort.by(Sort.Direction.DESC, "createdAt")
        );

        return transactions
                .findRecentTransactionsByAccountIds(accountIds, pageable)
                .stream()
                .map(transactionMapper::toResponse)
                .toList();
    }

    public SummaryResponse getSummary(Jwt jwt) {
        List<Long> accountIds = getAccountIds(jwt);

        YearMonth currentMonth = YearMonth.now();

        ZoneId zoneId = ZoneId.of("Asia/Kolkata");

        Instant startDate = currentMonth
                .atDay(1)
                .atStartOfDay(zoneId)
                .toInstant();

        Instant endDate = currentMonth
                .plusMonths(1)
                .atDay(1)
                .atStartOfDay(zoneId)
                .toInstant();


        return transactions.getSummaryByAccountId(accountIds, startDate, endDate);

    }

    public List<MonthlyTransactionResponse> getMonthlyAnalytics(Jwt jwt) {
        List<Long> accountIds = getAccountIds(jwt);

        YearMonth currentMonth = YearMonth.now();

        YearMonth startMonth = currentMonth.minusMonths(5);

        Instant startDate = startMonth.atDay(1).atStartOfDay(ZoneOffset.UTC).toInstant();
        Instant endDate = currentMonth.plusMonths(1).atDay(1).atStartOfDay(ZoneOffset.UTC)
                .toInstant();

        return transactions.getMonthlyAnalytics(accountIds, startDate, endDate);
    }

    public TransactionOverviewResponse getTransactionOverview(Jwt jwt) {
        List<Long> accountIds = getAccountIds(jwt);
        YearMonth currentMonth = YearMonth.now();
        ZoneId zoneId = ZoneId.of("Asia/Kolkata");

        Instant startDate = currentMonth
                .atDay(1)
                .atStartOfDay(zoneId)
                .toInstant();

        Instant endDate = currentMonth
                .plusMonths(1)
                .atDay(1)
                .atStartOfDay(zoneId)
                .toInstant();

        return transactions.getTransactionOverview(accountIds, Type.DEPOSIT, Type.WITHDRAWAL,
                Type.TRANSFER, Status.COMPLETED, startDate, endDate);


    }

    public List<Long> getAccountIds(Jwt jwt) {
        List<AccountNumberResponse> accountNumberResponses = accountServiceClient.getMyAccountNumbers(jwt);
        return accountNumberResponses.stream().map(AccountNumberResponse::id).toList();
    }
}
