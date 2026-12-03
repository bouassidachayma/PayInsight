package com.payinsight.security;

import java.util.List;
import java.util.Optional;

/** Where accounts are kept (MySQL in production, an in-memory map in tests). */
public interface AccountStore {

    Optional<Account> findByUsername(String username);

    List<Account> findAll();

    void insert(Account account);

    boolean updatePasswordHash(String username, String passwordHash);

    /** Removes the account(s) of a customer; returns how many were removed. */
    int deleteByCustomerId(String customerId);
}
