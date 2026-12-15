package com.fincore.repository;

import java.util.List;
import java.util.Optional;

/**
 * Generic repository abstraction mirroring enterprise data-access layers.
 */
public interface Repository<T, ID> {
    T save(T entity);

    Optional<T> findById(ID id);

    List<T> findAll();

    boolean existsById(ID id);

    void deleteById(ID id);
}
