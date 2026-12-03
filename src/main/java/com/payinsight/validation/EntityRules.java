package com.payinsight.validation;

import com.payinsight.model.Customer;
import com.payinsight.model.Merchant;
import com.payinsight.model.Terminal;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/** Validation rules for customers, merchants and terminals (same restrictions as payments.xsd). */
public final class EntityRules {

    private static final Pattern CUSTOMER_ID = Pattern.compile("C[0-9]{3,}");
    private static final Pattern MERCHANT_ID = Pattern.compile("M[0-9]{3,}");
    private static final Pattern TERMINAL_ID = Pattern.compile("T[0-9]{3,}");
    private static final Pattern EMAIL = Pattern.compile("[^@\\s]+@[^@\\s]+\\.[^@\\s]+");

    private EntityRules() {
    }

    public static List<String> validate(Customer c) {
        List<String> errors = new ArrayList<>();
        if (c == null) {
            errors.add("A customer is required.");
            return errors;
        }
        id(errors, c.getId(), CUSTOMER_ID, "C001");
        text(errors, c.getName(), "name", 100);
        text(errors, c.getCountry(), "country", 60);
        if (isBlank(c.getEmail())) {
            errors.add("email is required.");
        } else if (c.getEmail().length() > 150 || !EMAIL.matcher(c.getEmail()).matches()) {
            errors.add("email is not a valid e-mail address.");
        }
        return errors;
    }

    public static List<String> validate(Merchant m) {
        List<String> errors = new ArrayList<>();
        if (m == null) {
            errors.add("A merchant is required.");
            return errors;
        }
        id(errors, m.getId(), MERCHANT_ID, "M001");
        text(errors, m.getName(), "name", 100);
        text(errors, m.getCategory(), "category", 60);
        text(errors, m.getCountry(), "country", 60);
        return errors;
    }

    public static List<String> validate(Terminal t, ReferenceData ref) {
        List<String> errors = new ArrayList<>();
        if (t == null) {
            errors.add("A terminal is required.");
            return errors;
        }
        id(errors, t.getId(), TERMINAL_ID, "T001");
        text(errors, t.getLocation(), "location", 100);
        if (isBlank(t.getMerchantId())) {
            errors.add("merchantId is required.");
        } else if (!ref.merchantExists(t.getMerchantId())) {
            errors.add("Merchant " + t.getMerchantId() + " does not exist.");
        }
        if (!"POS".equals(t.getType()) && !"ATM".equals(t.getType())) {
            errors.add("type must be one of [ATM, POS].");
        }
        if (!"active".equals(t.getStatus()) && !"inactive".equals(t.getStatus())) {
            errors.add("status must be one of [active, inactive].");
        }
        return errors;
    }

    private static void id(List<String> errors, String value, Pattern pattern, String example) {
        if (isBlank(value)) {
            errors.add("id is required.");
        } else if (!pattern.matcher(value).matches()) {
            errors.add("id must look like " + example + ".");
        }
    }

    private static void text(List<String> errors, String value, String field, int max) {
        if (isBlank(value)) {
            errors.add(field + " is required.");
        } else if (value.length() > max) {
            errors.add(field + " is too long (maximum " + max + " characters).");
        }
    }

    private static boolean isBlank(String s) {
        return s == null || s.isBlank();
    }
}
