package com.banking.ledgerservice.service;

import com.banking.ledgerservice.dto.LedgerEntryResponse;
import com.banking.ledgerservice.dto.LedgerPostingRequest;
import com.banking.ledgerservice.dto.LedgerPostingResponse;
import com.banking.ledgerservice.dto.DailyBalanceSnapshotResponse;
import com.banking.ledgerservice.dto.TransactionEvent;

import java.time.LocalDate;
import java.util.List;


public interface LedgerService {

    LedgerPostingResponse postEntries(LedgerPostingRequest request);

    LedgerEntryResponse getEntryById(Long entryId);

    void  createTransactionEvent(TransactionEvent transactionEvent);

    List<DailyBalanceSnapshotResponse> getDailyBalanceHistory(
            Long accountId, LocalDate startDate, LocalDate endDate);

    void createDailySnapshots(LocalDate date);

}
