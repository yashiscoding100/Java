package com.fincore.exception;

import java.math.BigDecimal;

public class InsufficientFundsException extends BankingException {
    public InsufficientFundsException(String accountId, BigDecimal requested, BigDecimal available) {
        super(String.format("Insufficient funds in account %s: requested %s, available %s",
                accountId, requested, available));
    }
}
