package com.fincore.model;

import java.math.BigDecimal;

/**
 * Savings account enforcing a minimum balance floor and earning annual interest.
 */
public class SavingsAccount extends Account {
    public static final BigDecimal DEFAULT_MIN_BALANCE = new BigDecimal("500.00");
    public static final BigDecimal DEFAULT_INTEREST_RATE = new BigDecimal("0.04"); // 4.0% p.a.

    private final BigDecimal minimumBalance;
    private final BigDecimal annualInterestRate;

    public SavingsAccount(String accountId, String holderName, BigDecimal initialBalance) {
        this(accountId, holderName, initialBalance, DEFAULT_MIN_BALANCE, DEFAULT_INTEREST_RATE);
    }

    public SavingsAccount(String accountId, String holderName, BigDecimal initialBalance,
                          BigDecimal minimumBalance, BigDecimal annualInterestRate) {
        super(accountId, holderName, AccountType.SAVINGS, initialBalance);
        this.minimumBalance = normalize(minimumBalance);
        this.annualInterestRate = annualInterestRate;
    }

    @Override
    protected BigDecimal getAvailableBalanceInternal(BigDecimal currentBalance) {
        BigDecimal withdrawable = currentBalance.subtract(minimumBalance);
        return withdrawable.compareTo(BigDecimal.ZERO) > 0 ? normalize(withdrawable) : BigDecimal.ZERO.setScale(2);
    }

    @Override
    public BigDecimal getAnnualInterestRate() {
        return annualInterestRate;
    }

    public BigDecimal getMinimumBalance() {
        return minimumBalance;
    }
}
