package com.banking.ledgerservice.service.impl;

import com.banking.ledgerservice.constant.EntryType;
import com.banking.ledgerservice.dto.*;
import com.banking.ledgerservice.entity.DailyBalanceSnapshot;
import com.banking.ledgerservice.entity.LedgerEntry;
import com.banking.ledgerservice.exception.DuplicateLedgerEntryException;
import com.banking.ledgerservice.exception.InvalidLedgerEntryException;
import com.banking.ledgerservice.exception.LedgerEntryNotFoundException;
import com.banking.ledgerservice.mapper.LedgerEntryMapper;
import com.banking.ledgerservice.repository.DailyBalanceSnapshotRepository;
import com.banking.ledgerservice.repository.LedgerEntryRepository;
import com.banking.ledgerservice.service.LedgerService;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.DateTimeException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Currency;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

@Service
public class LedgerServiceImpl implements LedgerService {
    private static final long CLEARING_ACCOUNT_ID = 0L;

    private final LedgerEntryRepository ledgerEntryRepository;
    private final DailyBalanceSnapshotRepository dailyBalanceSnapshotRepository;
    private final LedgerEntryMapper ledgerEntryMapper;

    public LedgerServiceImpl(
            LedgerEntryRepository ledgerEntryRepository,
            DailyBalanceSnapshotRepository dailyBalanceSnapshotRepository,
            LedgerEntryMapper ledgerEntryMapper) {
        this.ledgerEntryRepository = ledgerEntryRepository;
        this.dailyBalanceSnapshotRepository = dailyBalanceSnapshotRepository;
        this.ledgerEntryMapper = ledgerEntryMapper;
    }

    @Override
    @Transactional
    public LedgerPostingResponse postEntries(LedgerPostingRequest request) {
        ValidatedPosting posting = validateAndNormalize(request);

        if (hasExistingPosting(posting)) {
            throw duplicatePosting(posting.transactionId());
        }

        List<LedgerEntry> entries = List.of(
                newEntry(posting.transactionId(), posting.debitAccountId(), EntryType.DEBIT, posting.amount(), posting.currency()),
                newEntry(posting.transactionId(), posting.creditAccountId(), EntryType.CREDIT, posting.amount(), posting.currency())
        );

        try {
            List<LedgerEntryResponse> responses = ledgerEntryRepository.saveAllAndFlush(entries).stream()
                    .map(ledgerEntryMapper::toResponse)
                    .toList();
            return new LedgerPostingResponse(posting.transactionId(), responses);
        } catch (DataIntegrityViolationException exception) {
            throw duplicatePosting(posting.transactionId());
        }
    }

    @Override
    @Transactional(readOnly = true)
    public LedgerEntryResponse getEntryById(Long entryId) {
        validatePositiveId(entryId, "Ledger entry ID");
        return ledgerEntryRepository.findById(entryId)
                .map(ledgerEntryMapper::toResponse)
                .orElseThrow(() -> new LedgerEntryNotFoundException(entryId));
    }

    @Override
    @Transactional
    public void createTransactionEvent(TransactionEvent event) {
        if (event == null
                || event.transactionId() == null
                || event.status() == null) {
            throw new IllegalArgumentException("Invalid transaction event");
        }
        if (!"COMPLETED".equalsIgnoreCase(event.status())) {
            return;
        }
        if (ledgerEntryRepository.existsByTransactionId(event.transactionId())) {
            return;
        }
        if (event.amount() == null || event.amount().signum() <= 0
                || event.amount().scale() > 2
                || event.amount().precision() - event.amount().scale() > 17) {
            throw new IllegalArgumentException("Invalid transaction amount");
        }
        String currency = normalizeCurrency(event.currency());
        BigDecimal amount = event.amount().setScale(2, RoundingMode.UNNECESSARY);
        if (event.transactionType() == null) {
            throw new IllegalArgumentException("Invalid transaction event");
        }

        List<LedgerEntry> entries = switch (event.transactionType().trim().toUpperCase(Locale.ROOT)) {
            case "TRANSFER" -> createTransferEntries(event, amount, currency);
            case "DEPOSIT" -> createDepositEntries(event, amount, currency);
            case "WITHDRAWAL" -> createWithdrawalEntries(event, amount, currency);
            default -> throw new IllegalArgumentException("Unsupported transaction type");
        };

        try {
            ledgerEntryRepository.saveAllAndFlush(entries);
        } catch (DataIntegrityViolationException exception) {
            // The transaction ID is the idempotency key for Kafka event delivery.
        }
    }

    @Override
    @Transactional
    public List<DailyBalanceSnapshotResponse> getDailyBalanceHistory(
            Long accountId, LocalDate startDate, LocalDate endDate) {
        validatePositiveId(accountId, "Account ID");
        if (startDate == null || endDate == null || startDate.isAfter(endDate)) {
            throw new InvalidLedgerEntryException("A valid inclusive start and end date range is required");
        }

        final LocalDate dayAfterEnd;
        try {
            dayAfterEnd = endDate.plusDays(1);
        } catch (DateTimeException exception) {
            throw new InvalidLedgerEntryException("End date is outside the supported range");
        }

        Instant startInclusive = startDate.atStartOfDay(ZoneOffset.UTC).toInstant();
        Instant endExclusive = dayAfterEnd.atStartOfDay(ZoneOffset.UTC).toInstant();
        BigDecimal balance = ledgerEntryRepository
                .findByAccountIdAndCreatedAtBeforeOrderByCreatedAtAsc(accountId, startInclusive)
                .stream()
                .map(this::balanceChange)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        Map<LocalDate, DayTotals> dailyTotals = new HashMap<>();
        ledgerEntryRepository
                .findByAccountIdAndCreatedAtGreaterThanEqualAndCreatedAtLessThanOrderByCreatedAtAsc(
                        accountId, startInclusive, endExclusive)
                .forEach(entry -> {
                    LocalDate entryDate = entry.getCreatedAt().atZone(ZoneOffset.UTC).toLocalDate();
                    dailyTotals.computeIfAbsent(entryDate, ignored -> new DayTotals())
                            .add(entry);
                });

        List<DailyBalanceSnapshot> snapshots = new ArrayList<>();
        for (LocalDate date = startDate; !date.isAfter(endDate); date = date.plusDays(1)) {
            LocalDate snapshotDate = date;
            DayTotals totals = dailyTotals.getOrDefault(date, new DayTotals());
            DailyBalanceSnapshot snapshot = dailyBalanceSnapshotRepository
                    .findByAccountIdAndSnapshotDate(accountId, date)
                    .orElseGet(() -> new DailyBalanceSnapshot(accountId, snapshotDate));
            snapshot.setOpeningBalance(balance);
            snapshot.setTotalCredits(totals.credits);
            snapshot.setTotalDebits(totals.debits);
            balance = balance.add(totals.credits).subtract(totals.debits);
            snapshot.setClosingBalance(balance);
            snapshots.add(snapshot);
        }

        dailyBalanceSnapshotRepository.saveAll(snapshots);
        return snapshots.stream()
                .map(snapshot -> new DailyBalanceSnapshotResponse(
                        snapshot.getAccountId(),
                        snapshot.getSnapshotDate(),
                        snapshot.getOpeningBalance(),
                        snapshot.getTotalCredits(),
                        snapshot.getTotalDebits(),
                        snapshot.getClosingBalance()))
                .toList();
    }

    @Override
    @Transactional
    public void createDailySnapshots(LocalDate date) {
        if (date == null) {
            throw new InvalidLedgerEntryException("Snapshot date is required");
        }
        ledgerEntryRepository.findDistinctAccountIds().stream()
                .filter(accountId -> accountId > 0)
                .forEach(accountId -> getDailyBalanceHistory(accountId, date, date));
    }

    private BigDecimal balanceChange(LedgerEntry entry) {
        return entry.getEntryType() == EntryType.CREDIT
                ? entry.getAmount()
                : entry.getAmount().negate();
    }

    private static class DayTotals {
        private BigDecimal credits = BigDecimal.ZERO;
        private BigDecimal debits = BigDecimal.ZERO;

        private void add(LedgerEntry entry) {
            if (entry.getEntryType() == EntryType.CREDIT) {
                credits = credits.add(entry.getAmount());
            } else {
                debits = debits.add(entry.getAmount());
            }
        }
    }


    private boolean hasExistingPosting(ValidatedPosting posting) {
        return ledgerEntryRepository.existsByTransactionId(posting.transactionId());
    }

    private LedgerEntry newEntry(UUID transactionId, Long accountId, EntryType entryType,
                                 BigDecimal amount, String currency) {
        LedgerEntry entry = new LedgerEntry();
        entry.setTransactionId(transactionId);
        entry.setAccountId(accountId);
        entry.setEntryType(entryType);
        entry.setAmount(amount);
        entry.setCurrency(currency);
        return entry;
    }

    private List<LedgerEntry> createTransferEntries(
            TransactionEvent event, BigDecimal amount, String currency) {
        validatePositiveId(event.sourceAccountId(), "Source account ID");
        validatePositiveId(event.destinationAccountId(), "Destination account ID");
        if (event.sourceAccountId().equals(event.destinationAccountId())) {
            throw new IllegalArgumentException("Source and destination accounts must differ");
        }
        LedgerEntry debit = newEntry(
                event.transactionId(), event.sourceAccountId(), EntryType.DEBIT, amount, currency);
        LedgerEntry credit = newEntry(
                event.transactionId(), event.destinationAccountId(), EntryType.CREDIT, amount, currency);
        debit.setEntryCategory(com.banking.ledgerservice.constant.LedgerEntryCategory.TRANSFER);
        credit.setEntryCategory(com.banking.ledgerservice.constant.LedgerEntryCategory.TRANSFER);
        if (event.completedAt() != null) {
            debit.setCreatedAt(event.completedAt());
            credit.setCreatedAt(event.completedAt());
        }
        return List.of(debit, credit);
    }

    private List<LedgerEntry> createDepositEntries(
            TransactionEvent event, BigDecimal amount, String currency) {
        validatePositiveId(event.destinationAccountId(), "Destination account ID");
        LedgerEntry debit = newEntry(
                event.transactionId(), CLEARING_ACCOUNT_ID, EntryType.DEBIT, amount, currency);
        LedgerEntry credit = newEntry(
                event.transactionId(), event.destinationAccountId(), EntryType.CREDIT, amount, currency);
        debit.setEntryCategory(com.banking.ledgerservice.constant.LedgerEntryCategory.DEPOSIT);
        credit.setEntryCategory(com.banking.ledgerservice.constant.LedgerEntryCategory.DEPOSIT);
        if (event.completedAt() != null) {
            debit.setCreatedAt(event.completedAt());
            credit.setCreatedAt(event.completedAt());
        }
        return List.of(debit, credit);
    }

    private List<LedgerEntry> createWithdrawalEntries(
            TransactionEvent event, BigDecimal amount, String currency) {
        validatePositiveId(event.sourceAccountId(), "Source account ID");
        LedgerEntry debit = newEntry(
                event.transactionId(), event.sourceAccountId(), EntryType.DEBIT, amount, currency);
        LedgerEntry credit = newEntry(
                event.transactionId(), CLEARING_ACCOUNT_ID, EntryType.CREDIT, amount, currency);
        debit.setEntryCategory(com.banking.ledgerservice.constant.LedgerEntryCategory.WITHDRAWAL);
        credit.setEntryCategory(com.banking.ledgerservice.constant.LedgerEntryCategory.WITHDRAWAL);
        if (event.completedAt() != null) {
            debit.setCreatedAt(event.completedAt());
            credit.setCreatedAt(event.completedAt());
        }
        return List.of(debit, credit);
    }

    private ValidatedPosting validateAndNormalize(LedgerPostingRequest request) {
        if (request == null) {
            throw new InvalidLedgerEntryException("Ledger posting request is required");
        }
        if (request.transactionId() == null) {
            throw new InvalidLedgerEntryException("Transaction ID is required");
        }
        validatePositiveId(request.debitAccountId(), "Debit account ID");
        validatePositiveId(request.creditAccountId(), "Credit account ID");
        if (request.debitAccountId().equals(request.creditAccountId())) {
            throw new InvalidLedgerEntryException("Debit and credit account IDs must be different");
        }
        if (request.amount() == null || request.amount().signum() <= 0 || request.amount().scale() > 2
                || request.amount().precision() - request.amount().scale() > 17) {
            throw new InvalidLedgerEntryException("Amount must be positive with at most 17 whole digits and 2 decimal places");
        }

        return new ValidatedPosting(
                request.transactionId(),
                request.debitAccountId(),
                request.creditAccountId(),
                request.amount().setScale(2, RoundingMode.UNNECESSARY),
                normalizeCurrency(request.currency())
        );
    }

    private String normalizeCurrency(String currency) {
        if (currency == null || !currency.matches("[A-Za-z]{3}")) {
            throw new InvalidLedgerEntryException("Currency must be a valid three-letter code");
        }
        String normalized = currency.toUpperCase(Locale.ROOT);
        try {
            Currency.getInstance(normalized);
            return normalized;
        } catch (IllegalArgumentException exception) {
            throw new InvalidLedgerEntryException("Currency must be a valid ISO 4217 code");
        }
    }

    private void validatePositiveId(Long id, String fieldName) {
        if (id == null || id <= 0) {
            throw new InvalidLedgerEntryException(fieldName + " must be positive");
        }
    }

    private DuplicateLedgerEntryException duplicatePosting(UUID transactionId) {
        return new DuplicateLedgerEntryException("Ledger entries have already been posted for transaction: " + transactionId);
    }

}
