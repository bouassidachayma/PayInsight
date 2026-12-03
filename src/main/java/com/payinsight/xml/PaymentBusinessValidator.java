package com.payinsight.xml;

import com.payinsight.model.Customer;
import com.payinsight.model.Merchant;
import com.payinsight.model.Terminal;
import com.payinsight.model.Transaction;
import com.payinsight.validation.EntityRules;
import com.payinsight.validation.TransactionRules;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Business validation of an XML document, after it has passed XSD validation.
 * It reuses exactly the same rules as the REST and SOAP services.
 */
public final class PaymentBusinessValidator {

    private PaymentBusinessValidator() {
    }

    public static List<String> validate(PaymentDocument document) {

        List<String> errors = new ArrayList<>();

        Set<String> emails = new HashSet<>();
        for (Customer c : document.getCustomers()) {
            for (String problem : EntityRules.validate(c)) {
                errors.add(c.getId() + ": " + problem);
            }
            if (c.getEmail() != null && !emails.add(c.getEmail().toLowerCase())) {
                errors.add(c.getId() + ": e-mail " + c.getEmail() + " is already used by another customer.");
            }
        }

        for (Merchant m : document.getMerchants()) {
            for (String problem : EntityRules.validate(m)) {
                errors.add(m.getId() + ": " + problem);
            }
        }

        for (Terminal t : document.getTerminals()) {
            for (String problem : EntityRules.validate(t, document)) {
                errors.add(t.getId() + ": " + problem);
            }
        }

        for (Transaction t : document.getTransactions()) {
            for (String problem : TransactionRules.validate(t, document)) {
                errors.add(t.getId() + ": " + problem);
            }
        }

        return errors;
    }
}
