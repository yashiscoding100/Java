package com.fincore.strategy;

import com.fincore.model.Account;
import com.fincore.model.Transaction;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

/**
 * Flags transactions that exceed a configured high-value threshold.
 */
public class HighValueTransactionStrategy implements FraudCheckStrategy {
    private final BigDecimal threshold;

    public HighValueTransactionStrategy(BigDecimal threshold) {
        this.threshold = threshold;
    }

    @Override
    public Optional<String> evaluate(Account sourceAccount, BigDecimal amount, List<Transaction> recentTransactions) {
        if (amount.compareTo(threshold) > 0) {
            return Optional.of(String.format(
                    "High-value transaction (%s) exceeds threshold (%s)", amount, threshold));
        }
        return Optional.empty();
    }
}
