package com.fincore.model;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Immutable ledger entry representing a financial transaction.
 */
public record Transaction(
        String transactionId,
        TransactionType type,
        String sourceAccountId,
        String targetAccountId,
        BigDecimal amount,
        Instant timestamp,
        TransactionStatus status,
        String description
) {
}
