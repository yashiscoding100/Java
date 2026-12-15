package com.fincore.exception;

public class AccountFrozenException extends BankingException {
    public AccountFrozenException(String accountId) {
        super("Operation denied: account " + accountId + " is currently FROZEN or CLOSED.");
    }
}
