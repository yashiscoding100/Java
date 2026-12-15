package com.fincore.model;

import com.fincore.exception.AccountFrozenException;
import com.fincore.exception.InsufficientFundsException;
import com.fincore.exception.InvalidAmountException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.concurrent.locks.ReentrantLock;

/**
 * Abstract base class for all bank accounts.
 * Uses ReentrantLock per account for fine-grained thread safety and
 * BigDecimal for exact monetary arithmetic.
 */
public abstract class Account {
    private final String accountId;
    private final String holderName;
    private final AccountType type;
    private final Instant createdAt;
    private final ReentrantLock lock = new ReentrantLock();

    private BigDecimal balance;
    private AccountStatus status;

    protected Account(String accountId, String holderName, AccountType type, BigDecimal initialBalance) {
        if (accountId == null || accountId.isBlank()) {
            throw new IllegalArgumentException("Account ID cannot be blank");
        }
        if (holderName == null || holderName.isBlank()) {
            throw new IllegalArgumentException("Holder name cannot be blank");
        }
        if (initialBalance == null || initialBalance.compareTo(BigDecimal.ZERO) < 0) {
            throw new InvalidAmountException("Initial balance cannot be negative");
        }
        this.accountId = accountId;
        this.holderName = holderName.trim();
        this.type = type;
        this.balance = normalize(initialBalance);
        this.status = AccountStatus.ACTIVE;
        this.createdAt = Instant.now();
    }

    public static BigDecimal normalize(BigDecimal amount) {
        return amount.setScale(2, RoundingMode.HALF_UP);
    }

    public ReentrantLock getLock() {
        return lock;
    }

    public String getAccountId() {
        return accountId;
    }

    public String getHolderName() {
        return holderName;
    }

    public AccountType getType() {
        return type;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public BigDecimal getBalance() {
        lock.lock();
        try {
            return balance;
        } finally {
            lock.unlock();
        }
    }

    public AccountStatus getStatus() {
        lock.lock();
        try {
            return status;
        } finally {
            lock.unlock();
        }
    }

    public void setStatus(AccountStatus status) {
        lock.lock();
        try {
            this.status = status;
        } finally {
            lock.unlock();
        }
    }

    public void deposit(BigDecimal amount) {
        validatePositiveAmount(amount);
        lock.lock();
        try {
            ensureActive();
            this.balance = normalize(this.balance.add(amount));
        } finally {
            lock.unlock();
        }
    }

    public void withdraw(BigDecimal amount) {
        validatePositiveAmount(amount);
        lock.lock();
        try {
            ensureActive();
            BigDecimal available = getAvailableBalanceInternal(this.balance);
            if (amount.compareTo(available) > 0) {
                throw new InsufficientFundsException(accountId, normalize(amount), available);
            }
            this.balance = normalize(this.balance.subtract(amount));
        } finally {
            lock.unlock();
        }
    }

    /**
     * Subclasses define how much can be withdrawn (e.g., minimum balance vs overdraft).
     */
    protected abstract BigDecimal getAvailableBalanceInternal(BigDecimal currentBalance);

    /**
     * Subclasses define their annual interest rate (0 if non-interest-bearing).
     */
    public abstract BigDecimal getAnnualInterestRate();

    protected void ensureActive() {
        if (this.status != AccountStatus.ACTIVE) {
            throw new AccountFrozenException(accountId);
        }
    }

    protected static void validatePositiveAmount(BigDecimal amount) {
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new InvalidAmountException("Transaction amount must be greater than zero");
        }
    }

    @Override
    public String toString() {
        return String.format("%s[%s] holder='%s', balance=%s, status=%s",
                type, accountId, holderName, getBalance(), getStatus());
    }
}
