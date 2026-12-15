package com.fincore.repository;

import com.fincore.model.Account;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

public class InMemoryAccountRepository implements Repository<Account, String> {
    private final ConcurrentHashMap<String, Account> store = new ConcurrentHashMap<>();

    @Override
    public Account save(Account entity) {
        store.put(entity.getAccountId(), entity);
        return entity;
    }

    @Override
    public Optional<Account> findById(String id) {
        return Optional.ofNullable(store.get(id));
    }

    @Override
    public List<Account> findAll() {
        return new ArrayList<>(store.values());
    }

    @Override
    public boolean existsById(String id) {
        return store.containsKey(id);
    }

    @Override
    public void deleteById(String id) {
        store.remove(id);
    }
}
