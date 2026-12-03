package com.payinsight.dao;

import com.payinsight.exception.ConflictException;
import com.payinsight.exception.DataAccessException;
import com.payinsight.exception.PayInsightException;
import com.payinsight.exception.ValidationException;

import java.sql.SQLException;

/** Shared helpers for the DAOs: translates MySQL errors into application exceptions. */
final class JdbcSupport {

    private JdbcSupport() {
    }

    static PayInsightException translate(String action, SQLException e) {
        switch (e.getErrorCode()) {
            case 1062: // duplicate key
                return new ConflictException("Cannot " + action + ": a record with the same identifier or unique value already exists.");
            case 1451: // parent row referenced by a child
                return new ConflictException("Cannot " + action + ": the record is still referenced by other records.");
            case 1452: // child row references a missing parent
                return new ConflictException("Cannot " + action + ": a referenced record does not exist.");
            case 3819: // CHECK constraint violated
                return new ValidationException("Cannot " + action + ": the data violates a database integrity rule.");
            default:
                return new DataAccessException("Cannot " + action + ": " + e.getMessage(), e);
        }
    }
}
