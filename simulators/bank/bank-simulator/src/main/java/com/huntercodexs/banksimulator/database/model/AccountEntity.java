package com.huntercodexs.banksimulator.database.model;

import com.huntercodexs.banksimulator.config.error.ApiError;
import com.huntercodexs.banksimulator.config.error.ApiException;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import javax.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

/** Account of a customer of the simulated bank (spec 042): balance in reais and the login lock. */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
@Table(name = "bank_accounts", uniqueConstraints = {
        @UniqueConstraint(name = "uk_bank_accounts_public_id", columnNames = "publicId"),
        @UniqueConstraint(name = "uk_bank_accounts_number", columnNames = {"branch", "number"})})
public class AccountEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 36, columnDefinition = "char(36)")
    private String publicId;

    @Column(nullable = false, length = 4)
    private String branch;

    @Column(nullable = false, length = 10)
    private String number;

    @Column(nullable = false, length = 80)
    private String holderName;

    @Column(nullable = false, length = 100)
    private String passwordHash;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal balance;

    @Column(nullable = false)
    private int failedAttempts;

    private LocalDateTime lockedUntil;

    @Version
    @Column(nullable = false)
    private long version;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    public static AccountEntity open(String branch, String number, String holderName, String passwordHash,
                                     BigDecimal balance, LocalDateTime now) {
        AccountEntity account = new AccountEntity();
        account.publicId = UUID.randomUUID().toString();
        account.branch = branch;
        account.number = number;
        account.holderName = holderName;
        account.passwordHash = passwordHash;
        account.balance = balance;
        account.createdAt = now;
        return account;
    }

    public boolean isLocked(LocalDateTime now) {
        return lockedUntil != null && now.isBefore(lockedUntil);
    }

    /** A wrong password; returns true when this one locked the account. */
    public boolean registerFailure(LocalDateTime now, int maxAttempts, long lockMinutes) {
        failedAttempts++;
        if (failedAttempts >= maxAttempts) {
            failedAttempts = 0;
            lockedUntil = now.plusMinutes(lockMinutes);
            return true;
        }
        return false;
    }

    public void clearFailures() {
        failedAttempts = 0;
        lockedUntil = null;
    }

    public void debit(BigDecimal amount) {
        if (balance.compareTo(amount) < 0) {
            throw new ApiException(ApiError.INSUFFICIENT_BALANCE);
        }
        balance = balance.subtract(amount);
    }

    public void credit(BigDecimal amount) {
        balance = balance.add(amount);
    }
}
