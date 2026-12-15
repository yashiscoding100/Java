package com.fincore.service;

import com.fincore.exception.AccountNotFoundException;
import com.fincore.exception.BankingException;
import com.fincore.exception.FraudAlertException;
import com.fincore.exception.InvalidAmountException;
import com.fincore.model.*;
import com.fincore.repository.InMemoryAccountRepository;
import com.fincore.repository.InMemoryTransactionRepository;
import com.fincore.strategy.FraudCheckStrategy;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.locks.ReentrantLock;
import java.util.stream.Collectors;

/**
 * Core banking engine coordinating accounts, atomic transfers, fraud detection,
 * interest accrual, and stream-based financial analytics.
 */
public class BankingService {
    private final InMemoryAccountRepository accountRepo;
    private final InMemoryTransactionRepository txRepo;
    private final List<FraudCheckStrategy> fraudStrategies;
    private final AuditService auditService;
    private final AtomicInteger accountSeq = new AtomicInteger(1000);
    private final AtomicInteger txSeq = new AtomicInteger(50000);

    public BankingService(
            InMemoryAccountRepository accountRepo,
            InMemoryTransactionRepository txRepo,
            List<FraudCheckStrategy> fraudStrategies,
            AuditService auditService) {
        this.accountRepo = accountRepo;
        this.txRepo = txRepo;
        this.fraudStrategies = new ArrayList<>(fraudStrategies);
        this.auditService = auditService;
    }

    public SavingsAccount createSavingsAccount(String holderName, BigDecimal initialDeposit) {
        String id = "SAV-" + accountSeq.incrementAndGet();
        SavingsAccount account = new SavingsAccount(id, holderName, initialDeposit);
        accountRepo.save(account);
        auditService.logAsync("CREATE_ACCOUNT", id, "Savings account opened for " + holderName);
        return account;
    }

    public CheckingAccount createCheckingAccount(String holderName, BigDecimal initialDeposit) {
        String id = "CHK-" + accountSeq.incrementAndGet();
        CheckingAccount account = new CheckingAccount(id, holderName, initialDeposit);
        accountRepo.save(account);
        auditService.logAsync("CREATE_ACCOUNT", id, "Checking account opened for " + holderName);
        return account;
    }

    public Account getAccount(String accountId) {
        return accountRepo.findById(accountId)
                .orElseThrow(() -> new AccountNotFoundException(accountId));
    }

    public List<Account> getAllAccounts() {
        return accountRepo.findAll();
    }

    public Transaction deposit(String accountId, BigDecimal amount, String description) {
        Account account = getAccount(accountId);
        account.deposit(amount);

        Transaction tx = recordTransaction(
                TransactionType.DEPOSIT,
                null,
                accountId,
                Account.normalize(amount),
                TransactionStatus.COMPLETED,
                description == null || description.isBlank() ? "Cash/Electronic Deposit" : description
        );
        auditService.logAsync("DEPOSIT", accountId, "Credited " + Account.normalize(amount));
        return tx;
    }

    public Transaction withdraw(String accountId, BigDecimal amount, String description) {
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new InvalidAmountException("Withdrawal amount must be greater than zero");
        }
        Account account = getAccount(accountId);
        runFraudChecks(account, amount, TransactionType.WITHDRAWAL);

        account.withdraw(amount);
        Transaction tx = recordTransaction(
                TransactionType.WITHDRAWAL,
                accountId,
                null,
                Account.normalize(amount),
                TransactionStatus.COMPLETED,
                description == null || description.isBlank() ? "Account Withdrawal" : description
        );
        auditService.logAsync("WITHDRAWAL", accountId, "Debited " + Account.normalize(amount));
        return tx;
    }

    /**
     * Executes an atomic, deadlock-free transfer between two accounts.
     * Locks are always acquired in deterministic lexicographical order of accountId.
     */
    public Transaction transfer(String sourceId, String targetId, BigDecimal amount, String description) {
        if (sourceId.equals(targetId)) {
            throw new BankingException("Source and target accounts must be different.");
        }
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new InvalidAmountException("Transfer amount must be greater than zero");
        }

        Account source = getAccount(sourceId);
        Account target = getAccount(targetId);

        runFraudChecks(source, amount, TransactionType.TRANSFER);

        // Deadlock-free lock ordering
        Account first = sourceId.compareTo(targetId) < 0 ? source : target;
        Account second = first == source ? target : source;

        ReentrantLock lock1 = first.getLock();
        ReentrantLock lock2 = second.getLock();

        lock1.lock();
        try {
            lock2.lock();
            try {
                source.withdraw(amount);
                target.deposit(amount);
            } finally {
                lock2.unlock();
            }
        } finally {
            lock1.unlock();
        }

        BigDecimal normalized = Account.normalize(amount);
        Transaction tx = recordTransaction(
                TransactionType.TRANSFER,
                sourceId,
                targetId,
                normalized,
                TransactionStatus.COMPLETED,
                description == null || description.isBlank() ? "Funds Transfer" : description
        );
        auditService.logAsync("TRANSFER", sourceId, "Transferred " + normalized + " to " + targetId);
        return tx;
    }

    public int applyMonthlyInterest() {
        int creditedCount = 0;
        for (Account account : accountRepo.findAll()) {
            if (account.getStatus() == AccountStatus.ACTIVE
                    && account.getAnnualInterestRate().compareTo(BigDecimal.ZERO) > 0) {
                BigDecimal monthlyRate = account.getAnnualInterestRate()
                        .divide(BigDecimal.valueOf(12), 8, RoundingMode.HALF_UP);
                BigDecimal interest = Account.normalize(account.getBalance().multiply(monthlyRate));
                if (interest.compareTo(BigDecimal.ZERO) > 0) {
                    account.deposit(interest);
                    recordTransaction(
                            TransactionType.INTEREST_CREDIT,
                            null,
                            account.getAccountId(),
                            interest,
                            TransactionStatus.COMPLETED,
                            "Monthly interest credit"
                    );
                    creditedCount++;
                }
            }
        }
        auditService.logAsync("INTEREST_RUN", null, "Credited monthly interest to " + creditedCount + " accounts");
        return creditedCount;
    }

    public void freezeAccount(String accountId) {
        Account account = getAccount(accountId);
        account.setStatus(AccountStatus.FROZEN);
        auditService.logAsync("FREEZE_ACCOUNT", accountId, "Account status changed to FROZEN");
    }

    public void unfreezeAccount(String accountId) {
        Account account = getAccount(accountId);
        account.setStatus(AccountStatus.ACTIVE);
        auditService.logAsync("UNFREEZE_ACCOUNT", accountId, "Account status changed to ACTIVE");
    }

    // ---- Stream-based Analytics ----

    public List<Transaction> getAccountStatement(String accountId) {
        getAccount(accountId);
        return txRepo.findByAccountId(accountId).stream()
                .sorted(Comparator.comparing(Transaction::timestamp).reversed())
                .toList();
    }

    public List<Account> getTopAccountsByBalance(int limit) {
        return accountRepo.findAll().stream()
                .sorted(Comparator.comparing(Account::getBalance).reversed())
                .limit(limit)
                .toList();
    }

    public Map<TransactionType, BigDecimal> getTransactionVolumeByType() {
        return txRepo.findAll().stream()
                .filter(tx -> tx.status() == TransactionStatus.COMPLETED)
                .collect(Collectors.groupingBy(
                        Transaction::type,
                        Collectors.reducing(BigDecimal.ZERO, Transaction::amount, BigDecimal::add)
                ));
    }

    public List<Transaction> getFlaggedTransactions() {
        return txRepo.findAll().stream()
                .filter(tx -> tx.status() == TransactionStatus.FLAGGED)
                .toList();
    }

    public List<Transaction> getAllTransactions() {
        return txRepo.findAll();
    }

    private void runFraudChecks(Account source, BigDecimal amount, TransactionType type) {
        List<Transaction> recent = txRepo.findByAccountId(source.getAccountId());
        for (FraudCheckStrategy strategy : fraudStrategies) {
            Optional<String> risk = strategy.evaluate(source, amount, recent);
            if (risk.isPresent()) {
                recordTransaction(
                        type,
                        source.getAccountId(),
                        null,
                        Account.normalize(amount),
                        TransactionStatus.FLAGGED,
                        "FLAGGED: " + risk.get()
                );
                auditService.logAsync("FRAUD_ALERT", source.getAccountId(), risk.get());
                throw new FraudAlertException(risk.get());
            }
        }
    }

    private Transaction recordTransaction(
            TransactionType type,
            String sourceId,
            String targetId,
            BigDecimal amount,
            TransactionStatus status,
            String description) {
        String txId = "TXN-" + txSeq.incrementAndGet();
        Transaction tx = new Transaction(txId, type, sourceId, targetId, amount, Instant.now(), status, description);
        return txRepo.save(tx);
    }

    public void shutdown() {
        auditService.shutdown();
    }
}
