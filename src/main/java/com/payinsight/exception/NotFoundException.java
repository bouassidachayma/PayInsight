package com.payinsight.exception;

/** The requested resource does not exist. */
public class NotFoundException extends PayInsightException {

    public NotFoundException(String message) {
        super(message);
    }
}
