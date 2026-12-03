package com.payinsight.dao;

import com.payinsight.config.DatabaseConnection;
import com.payinsight.model.Customer;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class CustomerDao {

    private static final String COLUMNS = "customer_id, name, email, country";

    public List<Customer> findAll() {
        String sql = "SELECT " + COLUMNS + " FROM customers ORDER BY customer_id";
        List<Customer> result = new ArrayList<>();
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                result.add(map(rs));
            }
        } catch (SQLException e) {
            throw JdbcSupport.translate("list customers", e);
        }
        return result;
    }

    public Optional<Customer> findById(String id) {
        String sql = "SELECT " + COLUMNS + " FROM customers WHERE customer_id = ?";
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(map(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw JdbcSupport.translate("read customer", e);
        }
    }

    public void insert(Customer customer) {
        String sql = "INSERT INTO customers (" + COLUMNS + ") VALUES (?, ?, ?, ?)";
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, customer.getId());
            ps.setString(2, customer.getName());
            ps.setString(3, customer.getEmail());
            ps.setString(4, customer.getCountry());
            ps.executeUpdate();
        } catch (SQLException e) {
            throw JdbcSupport.translate("create customer", e);
        }
    }

    public boolean update(Customer customer) {
        String sql = "UPDATE customers SET name = ?, email = ?, country = ? WHERE customer_id = ?";
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, customer.getName());
            ps.setString(2, customer.getEmail());
            ps.setString(3, customer.getCountry());
            ps.setString(4, customer.getId());
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw JdbcSupport.translate("update customer", e);
        }
    }

    public boolean delete(String id) {
        String sql = "DELETE FROM customers WHERE customer_id = ?";
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, id);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw JdbcSupport.translate("delete customer", e);
        }
    }

    private Customer map(ResultSet rs) throws SQLException {
        Customer customer = new Customer();
        customer.setId(rs.getString("customer_id"));
        customer.setName(rs.getString("name"));
        customer.setEmail(rs.getString("email"));
        customer.setCountry(rs.getString("country"));
        return customer;
    }
}
