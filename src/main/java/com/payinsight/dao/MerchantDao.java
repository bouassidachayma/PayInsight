package com.payinsight.dao;

import com.payinsight.config.DatabaseConnection;
import com.payinsight.model.Merchant;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class MerchantDao {

    private static final String COLUMNS = "merchant_id, name, category, country";

    public List<Merchant> findAll() {
        String sql = "SELECT " + COLUMNS + " FROM merchants ORDER BY merchant_id";
        List<Merchant> result = new ArrayList<>();
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                result.add(map(rs));
            }
        } catch (SQLException e) {
            throw JdbcSupport.translate("list merchants", e);
        }
        return result;
    }

    public Optional<Merchant> findById(String id) {
        String sql = "SELECT " + COLUMNS + " FROM merchants WHERE merchant_id = ?";
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(map(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw JdbcSupport.translate("read merchant", e);
        }
    }

    public void insert(Merchant merchant) {
        String sql = "INSERT INTO merchants (" + COLUMNS + ") VALUES (?, ?, ?, ?)";
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, merchant.getId());
            ps.setString(2, merchant.getName());
            ps.setString(3, merchant.getCategory());
            ps.setString(4, merchant.getCountry());
            ps.executeUpdate();
        } catch (SQLException e) {
            throw JdbcSupport.translate("create merchant", e);
        }
    }

    public boolean update(Merchant merchant) {
        String sql = "UPDATE merchants SET name = ?, category = ?, country = ? WHERE merchant_id = ?";
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, merchant.getName());
            ps.setString(2, merchant.getCategory());
            ps.setString(3, merchant.getCountry());
            ps.setString(4, merchant.getId());
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw JdbcSupport.translate("update merchant", e);
        }
    }

    public boolean delete(String id) {
        String sql = "DELETE FROM merchants WHERE merchant_id = ?";
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, id);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw JdbcSupport.translate("delete merchant", e);
        }
    }

    private Merchant map(ResultSet rs) throws SQLException {
        Merchant merchant = new Merchant();
        merchant.setId(rs.getString("merchant_id"));
        merchant.setName(rs.getString("name"));
        merchant.setCategory(rs.getString("category"));
        merchant.setCountry(rs.getString("country"));
        return merchant;
    }
}
