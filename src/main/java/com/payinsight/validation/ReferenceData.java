package com.payinsight.validation;

import com.payinsight.model.Terminal;

/**
 * Read-only access to the reference data that business rules need.
 * Implemented once on top of the database (REST/SOAP) and once on top of an XML document,
 * so the same rules are applied everywhere.
 */
public interface ReferenceData {

    boolean customerExists(String customerId);

    boolean merchantExists(String merchantId);

    /** Returns the terminal, or null when it does not exist. */
    Terminal findTerminal(String terminalId);

    boolean errorCodeExists(String code);
}
