package com.payinsight.dao;

import com.payinsight.config.DatabaseConnection;
import com.payinsight.model.ChannelStatistics;
import com.payinsight.model.Transaction;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class TransactionDao {

    private static final String COLUMNS =
            "transaction_id, customer_id, merchant_id, channel, payment_method, transaction_type, "
                    + "terminal_id, amount, currency, transaction_date, status, error_code";

    /** Lists transactions, newest first, applying the optional filter. */
    public List<Transaction> findAll(TransactionFilter filter) {
        StringBuilder sql = new StringBuilder("SELECT " + COLUMNS + " FROM transactions WHERE 1 = 1");
        List<Object> params = new ArrayList<>();

        if (filter != null) {
            if (filter.getChannel() != null) {
                sql.append(" AND channel = ?");
                params.add(filter.getChannel());
            }
            if (filter.getStatus() != null) {
                sql.append(" AND status = ?");
                params.add(filter.getStatus());
            }
            if (filter.getCustomerId() != null) {
                sql.append(" AND customer_id = ?");
                params.add(filter.getCustomerId());
            }
            if (filter.getMerchantId() != null) {
                sql.append(" AND merchant_id = ?");
                params.add(filter.getMerchantId());
            }
            if (filter.getMinAmount() != null) {
                sql.append(" AND amount > ?");
                params.add(filter.getMinAmount());
            }
        }
        sql.append(" ORDER BY transaction_date DESC, transaction_id DESC");

        List<Transaction> result = new ArrayList<>();
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql.toString())) {
            for (int i = 0; i < params.size(); i++) {
                ps.setObject(i + 1, params.get(i));
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    result.add(map(rs));
                }
            }
        } catch (SQLException e) {
            throw JdbcSupport.translate("list transactions", e);
        }
        return result;
    }

    public Optional<Transaction> findById(String id) {
        String sql = "SELECT " + COLUMNS + " FROM transactions WHERE transaction_id = ?";
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(map(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw JdbcSupport.translate("read transaction", e);
        }
    }

    public void insert(Transaction t) {
        String sql = "INSERT INTO transactions (" + COLUMNS + ") VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, t.getId());
            ps.setString(2, t.getCustomerId());
            ps.setString(3, t.getMerchantId());
            ps.setString(4, t.getChannel());
            ps.setString(5, t.getPaymentMethod());
            ps.setString(6, t.getTransactionType());
            setNullableString(ps, 7, t.getTerminalId());
            ps.setBigDecimal(8, t.getAmount());
            ps.setString(9, t.getCurrency());
            ps.setDate(10, Date.valueOf(LocalDate.parse(t.getDate())));
            ps.setString(11, t.getStatus());
            setNullableString(ps, 12, t.getErrorCode());
            ps.executeUpdate();
        } catch (SQLException e) {
            throw JdbcSupport.translate("create transaction", e);
        }
    }

    public boolean update(Transaction t) {
        String sql = "UPDATE transactions SET customer_id = ?, merchant_id = ?, channel = ?, payment_method = ?, "
                + "transaction_type = ?, terminal_id = ?, amount = ?, currency = ?, transaction_date = ?, "
                + "status = ?, error_code = ? WHERE transaction_id = ?";
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, t.getCustomerId());
            ps.setString(2, t.getMerchantId());
            ps.setString(3, t.getChannel());
            ps.setString(4, t.getPaymentMethod());
            ps.setString(5, t.getTransactionType());
            setNullableString(ps, 6, t.getTerminalId());
            ps.setBigDecimal(7, t.getAmount());
            ps.setString(8, t.getCurrency());
            ps.setDate(9, Date.valueOf(LocalDate.parse(t.getDate())));
            ps.setString(10, t.getStatus());
            setNullableString(ps, 11, t.getErrorCode());
            ps.setString(12, t.getId());
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw JdbcSupport.translate("update transaction", e);
        }
    }

    public boolean delete(String id) {
        String sql = "DELETE FROM transactions WHERE transaction_id = ?";
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, id);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw JdbcSupport.translate("delete transaction", e);
        }
    }

    /**
     * Next free identifier: TX followed by the highest existing number + 1 (at least 3 digits).
     * Two nodes can compute the same value at the same time; the primary key then rejects the second
     * insert and the business layer retries with a new value.
     */
    public String nextId() {
        String sql = "SELECT COALESCE(MAX(CAST(SUBSTRING(transaction_id, 3) AS UNSIGNED)), 0) + 1 "
                + "FROM transactions WHERE transaction_id REGEXP '^TX[0-9]+$'";
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            long next = rs.next() ? rs.getLong(1) : 1;
            return String.format("TX%03d", next);
        } catch (SQLException e) {
            throw JdbcSupport.translate("generate transaction id", e);
        }
    }

    public int count() {
        String sql = "SELECT COUNT(*) FROM transactions";
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            return rs.next() ? rs.getInt(1) : 0;
        } catch (SQLException e) {
            throw JdbcSupport.translate("count transactions", e);
        }
    }

    /** Monitoring figures per channel (only channels that have at least one transaction). */
    public List<ChannelStatistics> channelStatistics() {
        String sql = "SELECT channel, COUNT(*) AS total, "
                + "SUM(CASE WHEN status = 'approved' THEN 1 ELSE 0 END) AS approved, "
                + "SUM(CASE WHEN status = 'declined' THEN 1 ELSE 0 END) AS declined, "
                + "SUM(CASE WHEN status = 'pending' THEN 1 ELSE 0 END) AS pending, "
                + "COALESCE(SUM(CASE WHEN status = 'approved' THEN amount ELSE 0 END), 0) AS approved_amount "
                + "FROM transactions GROUP BY channel ORDER BY channel";
        List<ChannelStatistics> result = new ArrayList<>();
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                ChannelStatistics s = new ChannelStatistics();
                s.setChannel(rs.getString("channel"));
                s.setTransactionCount(rs.getInt("total"));
                s.setApprovedCount(rs.getInt("approved"));
                s.setDeclinedCount(rs.getInt("declined"));
                s.setPendingCount(rs.getInt("pending"));
                s.setApprovedAmount(rs.getBigDecimal("approved_amount"));
                result.add(s);
            }
        } catch (SQLException e) {
            throw JdbcSupport.translate("compute statistics", e);
        }
        return result;
    }

    private static void setNullableString(PreparedStatement ps, int index, String value) throws SQLException {
        if (value == null) {
            ps.setNull(index, Types.VARCHAR);
        } else {
            ps.setString(index, value);
        }
    }

    private Transaction map(ResultSet rs) throws SQLException {
        Transaction t = new Transaction();
        t.setId(rs.getString("transaction_id"));
        t.setCustomerId(rs.getString("customer_id"));
        t.setMerchantId(rs.getString("merchant_id"));
        t.setChannel(rs.getString("channel"));
        t.setPaymentMethod(rs.getString("payment_method"));
        t.setTransactionType(rs.getString("transaction_type"));
        t.setTerminalId(rs.getString("terminal_id"));
        BigDecimal amount = rs.getBigDecimal("amount");
        t.setAmount(amount);
        t.setCurrency(rs.getString("currency"));
        t.setDate(rs.getString("transaction_date"));
        t.setStatus(rs.getString("status"));
        t.setErrorCode(rs.getString("error_code"));
        return t;
    }
}
