package com.fincore.service;

import com.fincore.model.Account;
import com.fincore.model.Transaction;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/**
 * Exports accounts and transaction ledgers to CSV files using Java NIO.
 */
public class PersistenceService {

    public Path exportAccountsCsv(List<Account> accounts, Path outputPath) throws IOException {
        ensureParentDir(outputPath);
        try (BufferedWriter writer = Files.newBufferedWriter(outputPath)) {
            writer.write("AccountId,Type,HolderName,Balance,Status,CreatedAt");
            writer.newLine();
            for (Account acc : accounts) {
                writer.write(String.format("%s,%s,%s,%s,%s,%s",
                        acc.getAccountId(),
                        acc.getType(),
                        escapeCsv(acc.getHolderName()),
                        acc.getBalance(),
                        acc.getStatus(),
                        acc.getCreatedAt()));
                writer.newLine();
            }
        }
        return outputPath;
    }

    public Path exportTransactionsCsv(List<Transaction> transactions, Path outputPath) throws IOException {
        ensureParentDir(outputPath);
        try (BufferedWriter writer = Files.newBufferedWriter(outputPath)) {
            writer.write("TransactionId,Type,SourceAccount,TargetAccount,Amount,Status,Timestamp,Description");
            writer.newLine();
            for (Transaction tx : transactions) {
                writer.write(String.format("%s,%s,%s,%s,%s,%s,%s,%s",
                        tx.transactionId(),
                        tx.type(),
                        tx.sourceAccountId() == null ? "" : tx.sourceAccountId(),
                        tx.targetAccountId() == null ? "" : tx.targetAccountId(),
                        tx.amount(),
                        tx.status(),
                        tx.timestamp(),
                        escapeCsv(tx.description())));
                writer.newLine();
            }
        }
        return outputPath;
    }

    private static void ensureParentDir(Path path) throws IOException {
        if (path.getParent() != null) {
            Files.createDirectories(path.getParent());
        }
    }

    private static String escapeCsv(String value) {
        if (value == null) return "";
        if (value.contains(",") || value.contains("\"")) {
            return "\"" + value.replace("\"", "\"\"") + "\"";
        }
        return value;
    }
}
