package com.payinsight.exception;

/** Too many failed logins; try again later (HTTP 429). */
public class TooManyAttemptsException extends PayInsightException {

    public TooManyAttemptsException(String message) {
        super(message);
    }
}
