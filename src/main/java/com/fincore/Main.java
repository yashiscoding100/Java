package com.fincore;

import com.fincore.cli.BankingCli;
import com.fincore.exception.FraudAlertException;
import com.fincore.model.Account;
import com.fincore.repository.InMemoryAccountRepository;
import com.fincore.repository.InMemoryTransactionRepository;
import com.fincore.service.AuditService;
import com.fincore.service.BankingService;
import com.fincore.service.PersistenceService;
import com.fincore.strategy.FraudCheckStrategy;
import com.fincore.strategy.HighValueTransactionStrategy;
import com.fincore.strategy.VelocityCheckStrategy;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;

/**
 * Entry point for FinCore - Enterprise Banking & Transaction Engine.
 * Run with `--demo` to execute an automated end-to-end showcase, or without args for interactive CLI.
 */
public class Main {
    public static void main(String[] args) {
        InMemoryAccountRepository accountRepo = new InMemoryAccountRepository();
        InMemoryTransactionRepository txRepo = new InMemoryTransactionRepository();
        AuditService auditService = new AuditService(Path.of("data", "audit.log"));
        PersistenceService persistenceService = new PersistenceService();

        List<FraudCheckStrategy> fraudStrategies = List.of(
                new HighValueTransactionStrategy(new BigDecimal("10000.00")),
                new VelocityCheckStrategy(5, Duration.ofMinutes(1))
        );

        BankingService bankingService = new BankingService(accountRepo, txRepo, fraudStrategies, auditService);
        seedSampleData(bankingService);

        if (args.length > 0 && "--demo".equalsIgnoreCase(args[0])) {
            runDemo(bankingService, persistenceService);
            bankingService.shutdown();
            return;
        }

        new BankingCli(bankingService, persistenceService).start();
    }

    private static void seedSampleData(BankingService service) {
        Account a1 = service.createSavingsAccount("Aarav Sharma", new BigDecimal("8500.00"));
        Account a2 = service.createCheckingAccount("Priya Nair", new BigDecimal("4200.00"));
        Account a3 = service.createSavingsAccount("Rohan Verma", new BigDecimal("15000.00"));

        service.deposit(a1.getAccountId(), new BigDecimal("1500.00"), "Salary Bonus");
        service.transfer(a3.getAccountId(), a2.getAccountId(), new BigDecimal("1200.00"), "Project Reimbursement");
    }

    private static void runDemo(BankingService service, PersistenceService persistenceService) {
        System.out.println("=== FinCore Automated Showcase ===");
        System.out.println("\n1. Initial Seeded Accounts:");
        service.getAllAccounts().forEach(acc -> System.out.println("  " + acc));

        System.out.println("\n2. Applying Monthly Interest:");
        int credited = service.applyMonthlyInterest();
        System.out.println("  Credited interest to " + credited + " savings accounts.");

        System.out.println("\n3. Testing Fraud Detection Engine (High-Value > 10,000):");
        Account top = service.getTopAccountsByBalance(1).get(0);
        try {
            service.withdraw(top.getAccountId(), new BigDecimal("12500.00"), "Suspicious Wire");
        } catch (FraudAlertException e) {
            System.out.println("  Caught expected alert: " + e.getMessage());
        }

        System.out.println("\n4. Stream Analytics - Transaction Volume by Type:");
        service.getTransactionVolumeByType()
                .forEach((type, total) -> System.out.printf("  %-16s : %s%n", type, total));

        try {
            Path csv = persistenceService.exportAccountsCsv(
                    service.getAllAccounts(), Path.of("data", "accounts.csv"));
            System.out.println("\n5. Exported CSV snapshot to: " + csv);
        } catch (IOException e) {
            System.err.println("CSV export failed: " + e.getMessage());
        }
        System.out.println("\n=== Demo Complete ===");
    }
}
