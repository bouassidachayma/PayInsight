package com.payinsight.exception;

/** Credentials or token missing, wrong or expired (HTTP 401). */
public class AuthenticationException extends PayInsightException {

    public AuthenticationException(String message) {
        super(message);
    }
}
