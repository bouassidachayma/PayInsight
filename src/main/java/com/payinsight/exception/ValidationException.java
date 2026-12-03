package com.payinsight.exception;

import java.util.ArrayList;
import java.util.List;

/** The submitted data breaks a format or business rule. Carries every violation found. */
public class ValidationException extends PayInsightException {

    private final List<String> errors;

    public ValidationException(List<String> errors) {
        super(errors.size() == 1 ? errors.get(0) : "Validation failed (" + errors.size() + " problems).");
        this.errors = new ArrayList<>(errors);
    }

    public ValidationException(String error) {
        this(List.of(error));
    }

    public List<String> getErrors() {
        return errors;
    }
}
