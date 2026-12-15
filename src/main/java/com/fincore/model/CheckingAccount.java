package com.fincore.model;

import java.math.BigDecimal;

/**
 * Checking account supporting a configurable overdraft limit.
 */
public class CheckingAccount extends Account {
    public static final BigDecimal DEFAULT_OVERDRAFT_LIMIT = new BigDecimal("1000.00");

    private final BigDecimal overdraftLimit;

    public CheckingAccount(String accountId, String holderName, BigDecimal initialBalance) {
        this(accountId, holderName, initialBalance, DEFAULT_OVERDRAFT_LIMIT);
    }

    public CheckingAccount(String accountId, String holderName, BigDecimal initialBalance, BigDecimal overdraftLimit) {
        super(accountId, holderName, AccountType.CHECKING, initialBalance);
        this.overdraftLimit = normalize(overdraftLimit);
    }

    @Override
    protected BigDecimal getAvailableBalanceInternal(BigDecimal currentBalance) {
        return normalize(currentBalance.add(overdraftLimit));
    }

    @Override
    public BigDecimal getAnnualInterestRate() {
        return BigDecimal.ZERO;
    }

    public BigDecimal getOverdraftLimit() {
        return overdraftLimit;
    }
}
