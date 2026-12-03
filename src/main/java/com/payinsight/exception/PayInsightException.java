package com.payinsight.exception;

/** Base class of all application-specific exceptions. */
public class PayInsightException extends RuntimeException {

    public PayInsightException(String message) {
        super(message);
    }

    public PayInsightException(String message, Throwable cause) {
        super(message, cause);
    }
}
