package com.banking.ledgerservice.scheduler;

import com.banking.ledgerservice.service.LedgerService;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.ZoneOffset;

@Component
public class DailyBalanceSnapshotScheduler {

    private final LedgerService ledgerService;

    public DailyBalanceSnapshotScheduler(LedgerService ledgerService) {
        this.ledgerService = ledgerService;
    }

    @Scheduled(cron = "0 5 0 * * *", zone = "UTC")
    public void snapshotPreviousDay() {
        ledgerService.createDailySnapshots(LocalDate.now(ZoneOffset.UTC).minusDays(1));
    }
}
