package com.payinsight.exception;

/** Unexpected database failure (connection lost, SQL error...). Details are logged, not sent to clients. */
public class DataAccessException extends PayInsightException {

    public DataAccessException(String message, Throwable cause) {
        super(message, cause);
    }
}
