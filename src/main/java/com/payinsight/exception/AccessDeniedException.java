package com.payinsight.exception;

/** The authenticated user is not allowed to do this (HTTP 403). */
public class AccessDeniedException extends PayInsightException {

    public AccessDeniedException(String message) {
        super(message);
    }
}
