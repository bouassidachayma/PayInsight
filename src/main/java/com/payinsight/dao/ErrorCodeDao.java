package com.payinsight.dao;

import com.payinsight.config.DatabaseConnection;
import com.payinsight.model.ErrorCode;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/** Error codes are reference data: read-only. */
public class ErrorCodeDao {

    public List<ErrorCode> findAll() {
        String sql = "SELECT code, description, severity FROM error_codes ORDER BY code";
        List<ErrorCode> result = new ArrayList<>();
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                ErrorCode e = new ErrorCode();
                e.setCode(rs.getString("code"));
                e.setDescription(rs.getString("description"));
                e.setSeverity(rs.getString("severity"));
                result.add(e);
            }
        } catch (SQLException e) {
            throw JdbcSupport.translate("list error codes", e);
        }
        return result;
    }

    public boolean exists(String code) {
        String sql = "SELECT 1 FROM error_codes WHERE code = ?";
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, code);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        } catch (SQLException e) {
            throw JdbcSupport.translate("read error code", e);
        }
    }
}
