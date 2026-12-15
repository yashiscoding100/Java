package com.fincore.strategy;

import com.fincore.model.Account;
import com.fincore.model.Transaction;
import com.fincore.model.TransactionType;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * Flags rapid bursts of outgoing transactions within a short time window.
 */
public class VelocityCheckStrategy implements FraudCheckStrategy {
    private final int maxTransactionsInWindow;
    private final Duration window;

    public VelocityCheckStrategy(int maxTransactionsInWindow, Duration window) {
        this.maxTransactionsInWindow = maxTransactionsInWindow;
        this.window = window;
    }

    @Override
    public Optional<String> evaluate(Account sourceAccount, BigDecimal amount, List<Transaction> recentTransactions) {
        Instant cutoff = Instant.now().minus(window);
        long recentOutgoingCount = recentTransactions.stream()
                .filter(tx -> tx.sourceAccountId() != null && tx.sourceAccountId().equals(sourceAccount.getAccountId()))
                .filter(tx -> tx.type() == TransactionType.WITHDRAWAL || tx.type() == TransactionType.TRANSFER)
                .filter(tx -> tx.timestamp().isAfter(cutoff))
                .count();

        if (recentOutgoingCount >= maxTransactionsInWindow) {
            return Optional.of(String.format(
                    "Velocity limit exceeded: %d outgoing transactions within %ds",
                    recentOutgoingCount, window.toSeconds()));
        }
        return Optional.empty();
    }
}
