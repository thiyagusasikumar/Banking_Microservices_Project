package com.banking.ledgerservice.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;

@Entity
@Table(name = "daily_balance_snapshots", uniqueConstraints = {
        @UniqueConstraint(
                name = "uk_daily_balance_account_date",
                columnNames = {"account_id", "snapshot_date"}
        )
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DailyBalanceSnapshot {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "account_id", nullable = false, updatable = false)
    private Long accountId;

    @Column(name = "snapshot_date", nullable = false, updatable = false)
    private LocalDate snapshotDate;

    @Column(name = "opening_balance", nullable = false, precision = 19, scale = 2)
    private BigDecimal openingBalance;

    @Column(name = "total_credits", nullable = false, precision = 19, scale = 2)
    private BigDecimal totalCredits;

    @Column(name = "total_debits", nullable = false, precision = 19, scale = 2)
    private BigDecimal totalDebits;

    @Column(name = "closing_balance", nullable = false, precision = 19, scale = 2)
    private BigDecimal closingBalance;

//    protected DailyBalanceSnapshot() {
//    }
//
    public DailyBalanceSnapshot(Long accountId, LocalDate snapshotDate) {
        this.accountId = accountId;
        this.snapshotDate = snapshotDate;
    }

//    public Long getId() {
//        return id;
//    }
//
//    public Long getAccountId() {
//        return accountId;
//    }
//
//    public LocalDate getSnapshotDate() {
//        return snapshotDate;
//    }
//
//    public BigDecimal getOpeningBalance() {
//        return openingBalance;
//    }
//
//    public void setOpeningBalance(BigDecimal openingBalance) {
//        this.openingBalance = openingBalance;
//    }
//
//    public BigDecimal getTotalCredits() {
//        return totalCredits;
//    }
//
//    public void setTotalCredits(BigDecimal totalCredits) {
//        this.totalCredits = totalCredits;
//    }
//
//    public BigDecimal getTotalDebits() {
//        return totalDebits;
//    }
//
//    public void setTotalDebits(BigDecimal totalDebits) {
//        this.totalDebits = totalDebits;
//    }
//
//    public BigDecimal getClosingBalance() {
//        return closingBalance;
//    }
//
//    public void setClosingBalance(BigDecimal closingBalance) {
//        this.closingBalance = closingBalance;
//    }
}
