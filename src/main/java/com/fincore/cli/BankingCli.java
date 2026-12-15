package com.fincore.cli;

import com.fincore.exception.BankingException;
import com.fincore.model.Account;
import com.fincore.model.Transaction;
import com.fincore.model.TransactionType;
import com.fincore.service.BankingService;
import com.fincore.service.PersistenceService;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Scanner;

/**
 * Interactive console interface for the FinCore Banking Engine.
 */
public class BankingCli {
    private final BankingService bankingService;
    private final PersistenceService persistenceService;
    private final Scanner scanner;

    public BankingCli(BankingService bankingService, PersistenceService persistenceService) {
        this.bankingService = bankingService;
        this.persistenceService = persistenceService;
        this.scanner = new Scanner(System.in);
    }

    public void start() {
        printBanner();
        boolean running = true;
        while (running) {
            printMenu();
            String choice = scanner.nextLine().trim();
            try {
                switch (choice) {
                    case "1" -> createAccountFlow();
                    case "2" -> depositFlow();
                    case "3" -> withdrawFlow();
                    case "4" -> transferFlow();
                    case "5" -> viewAccountsFlow();
                    case "6" -> viewStatementFlow();
                    case "7" -> analyticsFlow();
                    case "8" -> applyInterestFlow();
                    case "9" -> toggleFreezeFlow();
                    case "10" -> exportCsvFlow();
                    case "0" -> running = false;
                    default -> System.out.println("Invalid option. Please choose 0-10.");
                }
            } catch (BankingException | IllegalArgumentException e) {
                System.out.println("[ERROR] " + e.getMessage());
            } catch (IOException e) {
                System.out.println("[IO ERROR] " + e.getMessage());
            }
        }
        bankingService.shutdown();
        System.out.println("Thank you for using FinCore Banking Engine. Goodbye!");
    }

    private void printBanner() {
        System.out.println("============================================================");
        System.out.println("   FinCore - Enterprise Banking & Transaction Engine (Java) ");
        System.out.println("============================================================");
    }

    private void printMenu() {
        System.out.println("\n--- Main Menu ---");
        System.out.println("1.  Open New Account (Savings / Checking)");
        System.out.println("2.  Deposit Funds");
        System.out.println("3.  Withdraw Funds");
        System.out.println("4.  Transfer Funds (Atomic & Deadlock-Free)");
        System.out.println("5.  List All Accounts");
        System.out.println("6.  View Account Statement");
        System.out.println("7.  Financial Analytics & Fraud Alerts");
        System.out.println("8.  Run Monthly Interest Credit");
        System.out.println("9.  Freeze / Unfreeze Account");
        System.out.println("10. Export Accounts & Ledger to CSV");
        System.out.println("0.  Exit");
        System.out.print("Select option: ");
    }

    private void createAccountFlow() {
        System.out.print("Account Type (1 = Savings, 2 = Checking): ");
        String type = scanner.nextLine().trim();
        System.out.print("Account Holder Name: ");
        String holder = scanner.nextLine().trim();
        System.out.print("Initial Deposit Amount: ");
        BigDecimal amount = new BigDecimal(scanner.nextLine().trim());

        Account account = switch (type) {
            case "1" -> bankingService.createSavingsAccount(holder, amount);
            case "2" -> bankingService.createCheckingAccount(holder, amount);
            default -> throw new IllegalArgumentException("Invalid account type selection.");
        };
        System.out.println("Created: " + account);
    }

    private void depositFlow() {
        System.out.print("Account ID: ");
        String id = scanner.nextLine().trim();
        System.out.print("Amount: ");
        BigDecimal amount = new BigDecimal(scanner.nextLine().trim());
        System.out.print("Description: ");
        String desc = scanner.nextLine().trim();

        Transaction tx = bankingService.deposit(id, amount, desc);
        System.out.println("Deposit successful: " + tx.transactionId() + " | Amount: " + tx.amount());
    }

    private void withdrawFlow() {
        System.out.print("Account ID: ");
        String id = scanner.nextLine().trim();
        System.out.print("Amount: ");
        BigDecimal amount = new BigDecimal(scanner.nextLine().trim());
        System.out.print("Description: ");
        String desc = scanner.nextLine().trim();

        Transaction tx = bankingService.withdraw(id, amount, desc);
        System.out.println("Withdrawal successful: " + tx.transactionId() + " | Amount: " + tx.amount());
    }

    private void transferFlow() {
        System.out.print("Source Account ID: ");
        String from = scanner.nextLine().trim();
        System.out.print("Target Account ID: ");
        String to = scanner.nextLine().trim();
        System.out.print("Amount: ");
        BigDecimal amount = new BigDecimal(scanner.nextLine().trim());
        System.out.print("Description: ");
        String desc = scanner.nextLine().trim();

        Transaction tx = bankingService.transfer(from, to, amount, desc);
        System.out.println("Transfer completed: " + tx.transactionId() + " | " + from + " -> " + to + " : " + tx.amount());
    }

    private void viewAccountsFlow() {
        List<Account> accounts = bankingService.getAllAccounts();
        if (accounts.isEmpty()) {
            System.out.println("No accounts found.");
            return;
        }
        System.out.printf("%-10s | %-8s | %-20s | %-12s | %-8s%n",
                "ID", "TYPE", "HOLDER", "BALANCE", "STATUS");
        System.out.println("--------------------------------------------------------------------");
        for (Account acc : accounts) {
            System.out.printf("%-10s | %-8s | %-20s | %-12s | %-8s%n",
                    acc.getAccountId(), acc.getType(), acc.getHolderName(), acc.getBalance(), acc.getStatus());
        }
    }

    private void viewStatementFlow() {
        System.out.print("Account ID: ");
        String id = scanner.nextLine().trim();
        List<Transaction> txs = bankingService.getAccountStatement(id);
        if (txs.isEmpty()) {
            System.out.println("No transactions found for " + id);
            return;
        }
        for (Transaction tx : txs) {
            System.out.printf("%s | %-15s | %-10s -> %-10s | %10s | %-9s | %s%n",
                    tx.transactionId(),
                    tx.type(),
                    tx.sourceAccountId() == null ? "-" : tx.sourceAccountId(),
                    tx.targetAccountId() == null ? "-" : tx.targetAccountId(),
                    tx.amount(),
                    tx.status(),
                    tx.description());
        }
    }

    private void analyticsFlow() {
        System.out.println("\n--- Top Accounts by Balance ---");
        bankingService.getTopAccountsByBalance(3)
                .forEach(acc -> System.out.println("  " + acc));

        System.out.println("\n--- Transaction Volume by Type ---");
        Map<TransactionType, BigDecimal> volume = bankingService.getTransactionVolumeByType();
        volume.forEach((type, total) -> System.out.printf("  %-16s : %s%n", type, total));

        System.out.println("\n--- Flagged / Fraud Alerts ---");
        List<Transaction> flagged = bankingService.getFlaggedTransactions();
        if (flagged.isEmpty()) {
            System.out.println("  No flagged transactions.");
        } else {
            flagged.forEach(tx -> System.out.println("  " + tx.transactionId() + " | " + tx.description()));
        }
    }

    private void applyInterestFlow() {
        int count = bankingService.applyMonthlyInterest();
        System.out.println("Monthly interest credited to " + count + " eligible account(s).");
    }

    private void toggleFreezeFlow() {
        System.out.print("Account ID: ");
        String id = scanner.nextLine().trim();
        System.out.print("Action (1 = Freeze, 2 = Unfreeze): ");
        String action = scanner.nextLine().trim();
        if ("1".equals(action)) {
            bankingService.freezeAccount(id);
            System.out.println("Account " + id + " frozen.");
        } else if ("2".equals(action)) {
            bankingService.unfreezeAccount(id);
            System.out.println("Account " + id + " unfrozen.");
        } else {
            System.out.println("Invalid action.");
        }
    }

    private void exportCsvFlow() throws IOException {
        Path accPath = persistenceService.exportAccountsCsv(
                bankingService.getAllAccounts(), Path.of("data", "accounts.csv"));
        Path txPath = persistenceService.exportTransactionsCsv(
                bankingService.getAllTransactions(), Path.of("data", "transactions.csv"));
        System.out.println("Exported accounts to: " + accPath.toAbsolutePath());
        System.out.println("Exported transactions to: " + txPath.toAbsolutePath());
    }
}
