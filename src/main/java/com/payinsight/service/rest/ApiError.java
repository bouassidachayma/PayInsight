package com.payinsight.service.rest;

import java.util.ArrayList;
import java.util.List;

/** JSON body returned for every error: {"status":400,"error":"VALIDATION_FAILED","message":"...","details":[...]}. */
public class ApiError {

    private final int status;
    private final String error;
    private final String message;
    private final List<String> details;

    public ApiError(int status, String error, String message, List<String> details) {
        this.status = status;
        this.error = error;
        this.message = message;
        this.details = new ArrayList<>(details);
    }

    public int getStatus() {
        return status;
    }

    public String getError() {
        return error;
    }

    public String getMessage() {
        return message;
    }

    public List<String> getDetails() {
        return details;
    }
}
