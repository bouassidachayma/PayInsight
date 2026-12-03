package com.payinsight.exception;

/** The operation conflicts with existing data (duplicate identifier, record still referenced...). */
public class ConflictException extends PayInsightException {

    public ConflictException(String message) {
        super(message);
    }
}
