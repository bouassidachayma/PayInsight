package com.payinsight.dao;

import com.payinsight.config.DatabaseConnection;
import com.payinsight.security.Account;
import com.payinsight.security.AccountStore;
import com.payinsight.security.Role;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class AccountDao implements AccountStore {

    private static final String COLUMNS = "username, password_hash, role, customer_id, display_name";

    @Override
    public Optional<Account> findByUsername(String username) {
        String sql = "SELECT " + COLUMNS + " FROM accounts WHERE username = ?";
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, username);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(map(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw JdbcSupport.translate("read account", e);
        }
    }

    @Override
    public List<Account> findAll() {
        String sql = "SELECT " + COLUMNS + " FROM accounts ORDER BY username";
        List<Account> result = new ArrayList<>();
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                result.add(map(rs));
            }
        } catch (SQLException e) {
            throw JdbcSupport.translate("list accounts", e);
        }
        return result;
    }

    @Override
    public void insert(Account account) {
        String sql = "INSERT INTO accounts (" + COLUMNS + ") VALUES (?, ?, ?, ?, ?)";
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, account.getUsername());
            ps.setString(2, account.getPasswordHash());
            ps.setString(3, account.getRole().name());
            if (account.getCustomerId() == null) {
                ps.setNull(4, Types.VARCHAR);
            } else {
                ps.setString(4, account.getCustomerId());
            }
            ps.setString(5, account.getDisplayName());
            ps.executeUpdate();
        } catch (SQLException e) {
            throw JdbcSupport.translate("create account", e);
        }
    }

    @Override
    public boolean updatePasswordHash(String username, String passwordHash) {
        String sql = "UPDATE accounts SET password_hash = ? WHERE username = ?";
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, passwordHash);
            ps.setString(2, username);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw JdbcSupport.translate("update password", e);
        }
    }

    @Override
    public int deleteByCustomerId(String customerId) {
        String sql = "DELETE FROM accounts WHERE customer_id = ?";
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, customerId);
            return ps.executeUpdate();
        } catch (SQLException e) {
            throw JdbcSupport.translate("delete account", e);
        }
    }

    private Account map(ResultSet rs) throws SQLException {
        return new Account(rs.getString("username"), rs.getString("password_hash"),
                Role.valueOf(rs.getString("role")), rs.getString("customer_id"), rs.getString("display_name"));
    }
}
