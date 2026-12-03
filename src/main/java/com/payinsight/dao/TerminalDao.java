package com.payinsight.dao;

import com.payinsight.config.DatabaseConnection;
import com.payinsight.model.Terminal;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class TerminalDao {

    private static final String COLUMNS = "terminal_id, merchant_id, type, location, status";

    public List<Terminal> findAll() {
        String sql = "SELECT " + COLUMNS + " FROM terminals ORDER BY terminal_id";
        List<Terminal> result = new ArrayList<>();
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                result.add(map(rs));
            }
        } catch (SQLException e) {
            throw JdbcSupport.translate("list terminals", e);
        }
        return result;
    }

    public Optional<Terminal> findById(String id) {
        String sql = "SELECT " + COLUMNS + " FROM terminals WHERE terminal_id = ?";
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(map(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw JdbcSupport.translate("read terminal", e);
        }
    }

    public void insert(Terminal terminal) {
        String sql = "INSERT INTO terminals (" + COLUMNS + ") VALUES (?, ?, ?, ?, ?)";
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, terminal.getId());
            ps.setString(2, terminal.getMerchantId());
            ps.setString(3, terminal.getType());
            ps.setString(4, terminal.getLocation());
            ps.setString(5, terminal.getStatus());
            ps.executeUpdate();
        } catch (SQLException e) {
            throw JdbcSupport.translate("create terminal", e);
        }
    }

    public boolean update(Terminal terminal) {
        String sql = "UPDATE terminals SET merchant_id = ?, type = ?, location = ?, status = ? WHERE terminal_id = ?";
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, terminal.getMerchantId());
            ps.setString(2, terminal.getType());
            ps.setString(3, terminal.getLocation());
            ps.setString(4, terminal.getStatus());
            ps.setString(5, terminal.getId());
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw JdbcSupport.translate("update terminal", e);
        }
    }

    public boolean delete(String id) {
        String sql = "DELETE FROM terminals WHERE terminal_id = ?";
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, id);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw JdbcSupport.translate("delete terminal", e);
        }
    }

    private Terminal map(ResultSet rs) throws SQLException {
        Terminal terminal = new Terminal();
        terminal.setId(rs.getString("terminal_id"));
        terminal.setMerchantId(rs.getString("merchant_id"));
        terminal.setType(rs.getString("type"));
        terminal.setLocation(rs.getString("location"));
        terminal.setStatus(rs.getString("status"));
        return terminal;
    }
}
