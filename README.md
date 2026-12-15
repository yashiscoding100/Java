# FinCore — Enterprise Banking, Concurrency & Fraud Detection Engine

FinCore is a clean-architecture **Core Java** banking and transaction processing engine built to demonstrate enterprise Java engineering practices: **SOLID design**, **thread-safe concurrency**, **design patterns**, **Java Streams analytics**, **custom domain exceptions**, and **Java NIO persistence**.

---

## Key Engineering Highlights

- **Exact Monetary Arithmetic (`BigDecimal`)**: All balances, interest calculations, and ledger entries use `BigDecimal` with `RoundingMode.HALF_UP` to prevent floating-point precision errors.
- **Deadlock-Free Concurrent Transfers (`ReentrantLock`)**: `BankingService.transfer(...)` acquires per-account `ReentrantLock` instances in deterministic lexicographical order of `accountId`, eliminating lock-ordering deadlocks under concurrent bidirectional transfers.
- **Strategy Pattern for Fraud & Risk Detection**:
  - `HighValueTransactionStrategy`: Flags transactions exceeding a configurable threshold.
  - `VelocityCheckStrategy`: Flags rapid bursts of outgoing transactions within a sliding time window.
- **Repository & Service Layer Architecture**: Generic `Repository<T, ID>` abstraction (`InMemoryAccountRepository`, `InMemoryTransactionRepository`) backed by `ConcurrentHashMap` and `CopyOnWriteArrayList`.
- **Asynchronous Audit Logging (`ExecutorService` + Java NIO)**: `AuditService` logs account and transaction events asynchronously to `data/audit.log`.
- **Java Streams Analytics**: Top accounts by balance, transaction volume grouped by `TransactionType`, sorted account statements, and flagged transaction reports.
- **OOP & Domain Exceptions**: Abstract `Account` hierarchy (`SavingsAccount` with minimum balance & interest, `CheckingAccount` with overdraft limit) and custom `BankingException` hierarchy.

---

## Project Structure

```text
src/
├── main/java/com/fincore/
│   ├── Main.java                       # Entry point (--demo or interactive CLI)
│   ├── cli/BankingCli.java             # Interactive console UI
│   ├── exception/                      # Custom domain exceptions
│   ├── model/                          # Account hierarchy, Transaction & AuditEvent records
│   ├── repository/                     # Generic Repository & thread-safe implementations
│   ├── service/                        # BankingService, AuditService, PersistenceService
│   └── strategy/                       # FraudCheckStrategy implementations
└── test/java/com/fincore/
    └── BankingServiceTest.java         # Unit & multi-threaded concurrency tests
```

---

## How to Build & Run

Requires **Java 21+** (zero external dependencies needed).

### 1. Compile
```bash
javac -d out/main $(find src/main/java -name "*.java")
```
*(On Windows PowerShell)*:
```powershell
New-Item -ItemType Directory -Force -Path out\main, out\test | Out-Null
javac -d out\main (Get-ChildItem -Recurse -Filter *.java src\main\java | ForEach-Object FullName)
```

### 2. Run Automated Showcase (`--demo`)
```bash
java -cp out/main com.fincore.Main --demo
```

### 3. Run Interactive CLI
```bash
java -cp out/main com.fincore.Main
```

### 4. Run Unit & Concurrency Tests
```powershell
javac -cp out\main -d out\test (Get-ChildItem -Recurse -Filter *.java src\test\java | ForEach-Object FullName)
java -ea -cp "out\main;out\test" com.fincore.BankingServiceTest
```
