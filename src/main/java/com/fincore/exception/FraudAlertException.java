package com.fincore.exception;

public class FraudAlertException extends BankingException {
    public FraudAlertException(String reason) {
        super("Transaction blocked by fraud engine: " + reason);
    }
}
