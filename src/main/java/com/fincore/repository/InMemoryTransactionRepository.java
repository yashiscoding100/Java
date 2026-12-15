package com.fincore.repository;

import com.fincore.model.Transaction;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;

public class InMemoryTransactionRepository implements Repository<Transaction, String> {
    private final CopyOnWriteArrayList<Transaction> ledger = new CopyOnWriteArrayList<>();

    @Override
    public Transaction save(Transaction entity) {
        ledger.add(entity);
        return entity;
    }

    @Override
    public Optional<Transaction> findById(String id) {
        return ledger.stream()
                .filter(tx -> tx.transactionId().equals(id))
                .findFirst();
    }

    @Override
    public List<Transaction> findAll() {
        return new ArrayList<>(ledger);
    }

    @Override
    public boolean existsById(String id) {
        return findById(id).isPresent();
    }

    @Override
    public void deleteById(String id) {
        ledger.removeIf(tx -> tx.transactionId().equals(id));
    }

    public List<Transaction> findByAccountId(String accountId) {
        return ledger.stream()
                .filter(tx -> accountId.equals(tx.sourceAccountId()) || accountId.equals(tx.targetAccountId()))
                .toList();
    }
}
