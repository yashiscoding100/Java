package com.fincore.strategy;

import com.fincore.model.Account;
import com.fincore.model.Transaction;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

/**
 * Strategy interface for evaluating whether a transaction poses a fraud or compliance risk.
 */
@FunctionalInterface
public interface FraudCheckStrategy {
    /**
     * Evaluates a proposed debit/transfer transaction.
     *
     * @param sourceAccount      account being debited
     * @param amount             proposed transaction amount
     * @param recentTransactions recent transactions involving the source account
     * @return Optional containing a risk reason if flagged, or empty if clean
     */
    Optional<String> evaluate(Account sourceAccount, BigDecimal amount, List<Transaction> recentTransactions);
}
