package com.fincore;

import com.fincore.exception.AccountFrozenException;
import com.fincore.exception.FraudAlertException;
import com.fincore.exception.InsufficientFundsException;
import com.fincore.model.Account;
import com.fincore.model.TransactionType;
import com.fincore.repository.InMemoryAccountRepository;
import com.fincore.repository.InMemoryTransactionRepository;
import com.fincore.service.AuditService;
import com.fincore.service.BankingService;
import com.fincore.service.PersistenceService;
import com.fincore.strategy.HighValueTransactionStrategy;
import com.fincore.strategy.VelocityCheckStrategy;

import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.*;

/**
 * Comprehensive zero-dependency unit and concurrency test suite for FinCore.
 * Run with `java -ea` to enable assertions.
 */
public class BankingServiceTest {
    private static int passed = 0;

    public static void main(String[] args) throws Exception {
        testSavingsMinimumBalance();
        testCheckingOverdraft();
        testConcurrentBidirectionalTransfers();
        testHighValueFraudAlert();
        testVelocityFraudAlert();
        testFrozenAccountBlocksOperations();
        testMonthlyInterestAndAnalytics();
        testCsvExport();

        System.out.println("\nALL " + passed + " TEST SUITES PASSED SUCCESSFULLY!");
    }

    private static BankingService newService(Path tempDir) {
        return new BankingService(
                new InMemoryAccountRepository(),
                new InMemoryTransactionRepository(),
                List.of(
                        new HighValueTransactionStrategy(new BigDecimal("10000.00")),
                        new VelocityCheckStrategy(5, Duration.ofMinutes(1))
                ),
                new AuditService(tempDir.resolve("audit.log"))
        );
    }

    private static void testSavingsMinimumBalance() throws Exception {
        Path tmp = Files.createTempDirectory("fincore-test-1");
        BankingService service = newService(tmp);
        Account sav = service.createSavingsAccount("Test User", new BigDecimal("1000.00"));

        service.withdraw(sav.getAccountId(), new BigDecimal("400.00"), "ATM");
        assert sav.getBalance().compareTo(new BigDecimal("600.00")) == 0 : "Expected 600.00 balance";

        boolean threw = false;
        try {
            service.withdraw(sav.getAccountId(), new BigDecimal("200.00"), "Below min");
        } catch (InsufficientFundsException expected) {
            threw = true;
        }
        assert threw : "Expected InsufficientFundsException when breaching minimum balance";
        service.shutdown();
        pass("testSavingsMinimumBalance");
    }

    private static void testCheckingOverdraft() throws Exception {
        Path tmp = Files.createTempDirectory("fincore-test-2");
        BankingService service = newService(tmp);
        Account chk = service.createCheckingAccount("Checking User", new BigDecimal("200.00"));

        // Default overdraft is 1000.00, so withdrawing 500.00 should succeed (-300.00)
        service.withdraw(chk.getAccountId(), new BigDecimal("500.00"), "Rent");
        assert chk.getBalance().compareTo(new BigDecimal("-300.00")) == 0 : "Expected -300.00 overdraft balance";

        boolean threw = false;
        try {
            service.withdraw(chk.getAccountId(), new BigDecimal("800.00"), "Over limit");
        } catch (InsufficientFundsException expected) {
            threw = true;
        }
        assert threw : "Expected InsufficientFundsException when exceeding overdraft limit";
        service.shutdown();
        pass("testCheckingOverdraft");
    }

    private static void testConcurrentBidirectionalTransfers() throws Exception {
        Path tmp = Files.createTempDirectory("fincore-test-3");
        BankingService service = new BankingService(
                new InMemoryAccountRepository(),
                new InMemoryTransactionRepository(),
                List.of(), // disable velocity limit for stress test
                new AuditService(tmp.resolve("audit.log"))
        );

        Account a = service.createCheckingAccount("Alice", new BigDecimal("10000.00"));
        Account b = service.createCheckingAccount("Bob", new BigDecimal("10000.00"));

        ExecutorService pool = Executors.newFixedThreadPool(8);
        List<Callable<Void>> tasks = new ArrayList<>();
        for (int i = 0; i < 50; i++) {
            final int idx = i;
            tasks.add(() -> {
                if (idx % 2 == 0) {
                    service.transfer(a.getAccountId(), b.getAccountId(), new BigDecimal("10.00"), "A->B");
                } else {
                    service.transfer(b.getAccountId(), a.getAccountId(), new BigDecimal("10.00"), "B->A");
                }
                return null;
            });
        }

        List<Future<Void>> futures = pool.invokeAll(tasks, 10, TimeUnit.SECONDS);
        for (Future<Void> f : futures) {
            f.get();
        }
        pool.shutdown();

        BigDecimal total = a.getBalance().add(b.getBalance());
        assert total.compareTo(new BigDecimal("20000.00")) == 0
                : "Total balance must be conserved! Found: " + total;
        service.shutdown();
        pass("testConcurrentBidirectionalTransfers");
    }

    private static void testHighValueFraudAlert() throws Exception {
        Path tmp = Files.createTempDirectory("fincore-test-4");
        BankingService service = newService(tmp);
        Account acc = service.createCheckingAccount("Whale", new BigDecimal("50000.00"));

        boolean flagged = false;
        try {
            service.withdraw(acc.getAccountId(), new BigDecimal("15000.00"), "Large wire");
        } catch (FraudAlertException expected) {
            flagged = true;
        }
        assert flagged : "Expected FraudAlertException for amount > 10000";
        assert service.getFlaggedTransactions().size() == 1 : "Expected 1 flagged transaction";
        service.shutdown();
        pass("testHighValueFraudAlert");
    }

    private static void testVelocityFraudAlert() throws Exception {
        Path tmp = Files.createTempDirectory("fincore-test-5");
        BankingService service = newService(tmp);
        Account acc = service.createCheckingAccount("Rapid User", new BigDecimal("5000.00"));

        for (int i = 0; i < 5; i++) {
            service.withdraw(acc.getAccountId(), new BigDecimal("10.00"), "Tx " + i);
        }

        boolean flagged = false;
        try {
            service.withdraw(acc.getAccountId(), new BigDecimal("10.00"), "Tx 6");
        } catch (FraudAlertException expected) {
            flagged = true;
        }
        assert flagged : "Expected velocity FraudAlertException on 6th rapid withdrawal";
        service.shutdown();
        pass("testVelocityFraudAlert");
    }

    private static void testFrozenAccountBlocksOperations() throws Exception {
        Path tmp = Files.createTempDirectory("fincore-test-6");
        BankingService service = newService(tmp);
        Account acc = service.createSavingsAccount("Frozen User", new BigDecimal("2000.00"));
        service.freezeAccount(acc.getAccountId());

        boolean blocked = false;
        try {
            service.deposit(acc.getAccountId(), new BigDecimal("100.00"), "Attempt");
        } catch (AccountFrozenException expected) {
            blocked = true;
        }
        assert blocked : "Expected AccountFrozenException on frozen account";
        service.shutdown();
        pass("testFrozenAccountBlocksOperations");
    }

    private static void testMonthlyInterestAndAnalytics() throws Exception {
        Path tmp = Files.createTempDirectory("fincore-test-7");
        BankingService service = newService(tmp);
        service.createSavingsAccount("Saver", new BigDecimal("12000.00"));
        service.createCheckingAccount("Spender", new BigDecimal("1000.00"));

        int credited = service.applyMonthlyInterest();
        assert credited == 1 : "Expected only savings account to receive interest";

        Map<TransactionType, BigDecimal> volume = service.getTransactionVolumeByType();
        assert volume.containsKey(TransactionType.INTEREST_CREDIT) : "Expected INTEREST_CREDIT in volume map";
        assert service.getTopAccountsByBalance(1).get(0).getHolderName().equals("Saver");
        service.shutdown();
        pass("testMonthlyInterestAndAnalytics");
    }

    private static void testCsvExport() throws Exception {
        Path tmp = Files.createTempDirectory("fincore-test-8");
        BankingService service = newService(tmp);
        service.createSavingsAccount("CSV User", new BigDecimal("2500.00"));

        PersistenceService persistence = new PersistenceService();
        Path csv = persistence.exportAccountsCsv(service.getAllAccounts(), tmp.resolve("accounts.csv"));
        assert Files.exists(csv) : "CSV file should exist";
        String content = Files.readString(csv);
        assert content.contains("CSV User") : "CSV should contain account holder name";
        service.shutdown();
        pass("testCsvExport");
    }

    private static void pass(String name) {
        passed++;
        System.out.println("[PASS] " + name);
    }
}
