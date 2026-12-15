package com.fincore.exception;

/**
 * Base exception for all domain-level banking errors in FinCore.
 */
public class BankingException extends RuntimeException {
    public BankingException(String message) {
        super(message);
    }

    public BankingException(String message, Throwable cause) {
        super(message, cause);
    }
}
