package com.payinsight.validation;

import com.payinsight.model.Terminal;
import com.payinsight.model.Transaction;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Business rules for a transaction. This is the single source of truth: it is used by the XML
 * validator, by the REST service and by the SOAP service.
 *
 * Part 1 - format rules (same restrictions as payments.xsd).
 * Part 2 - consistency rules that XSD 1.0 cannot express (channel / terminal / method / status).
 */
public final class TransactionRules {

    public static final Set<String> CHANNELS = Set.of("ONLINE", "MOBILE", "ATM", "POS");
    public static final Set<String> PAYMENT_METHODS = Set.of("BANK_CARD", "DIGITAL_WALLET", "BANK_TRANSFER");
    public static final Set<String> TRANSACTION_TYPES = Set.of("PURCHASE", "WITHDRAWAL", "TRANSFER");
    public static final Set<String> STATUSES = Set.of("approved", "declined", "pending");
    public static final String CURRENCY = "TND";

    private static final Pattern ID = Pattern.compile("TX[0-9]{3,}");
    private static final Pattern ERROR_CODE = Pattern.compile("[0-9]{2}");
    private static final BigDecimal MAX_AMOUNT = new BigDecimal("9999999999.99");

    private TransactionRules() {
    }

    /** Returns every problem found; an empty list means the transaction is valid. */
    public static List<String> validate(Transaction t, ReferenceData ref) {

        List<String> errors = new ArrayList<>();

        if (t == null) {
            errors.add("A transaction is required.");
            return errors;
        }

        // ---------- Part 1: required fields and formats ----------
        require(errors, t.getId(), "id");
        require(errors, t.getCustomerId(), "customerId");
        require(errors, t.getMerchantId(), "merchantId");
        require(errors, t.getChannel(), "channel");
        require(errors, t.getPaymentMethod(), "paymentMethod");
        require(errors, t.getTransactionType(), "transactionType");
        require(errors, t.getCurrency(), "currency");
        require(errors, t.getDate(), "date");
        require(errors, t.getStatus(), "status");
        if (t.getAmount() == null) {
            errors.add("amount is required.");
        }

        if (t.getId() != null && !ID.matcher(t.getId()).matches()) {
            errors.add("id must look like TX001 (TX followed by at least 3 digits).");
        }
        if (t.getChannel() != null && !CHANNELS.contains(t.getChannel())) {
            errors.add("channel must be one of " + sorted(CHANNELS) + ".");
        }
        if (t.getPaymentMethod() != null && !PAYMENT_METHODS.contains(t.getPaymentMethod())) {
            errors.add("paymentMethod must be one of " + sorted(PAYMENT_METHODS) + ".");
        }
        if (t.getTransactionType() != null && !TRANSACTION_TYPES.contains(t.getTransactionType())) {
            errors.add("transactionType must be one of " + sorted(TRANSACTION_TYPES) + ".");
        }
        if (t.getStatus() != null && !STATUSES.contains(t.getStatus())) {
            errors.add("status must be one of " + sorted(STATUSES) + ".");
        }
        if (t.getCurrency() != null && !CURRENCY.equals(t.getCurrency())) {
            errors.add("currency must be " + CURRENCY + ".");
        }
        if (t.getAmount() != null) {
            if (t.getAmount().signum() <= 0) {
                errors.add("amount must be greater than zero.");
            } else if (t.getAmount().stripTrailingZeros().scale() > 2) {
                errors.add("amount cannot have more than 2 decimals.");
            } else if (t.getAmount().compareTo(MAX_AMOUNT) > 0) {
                errors.add("amount is too large.");
            }
        }
        if (t.getDate() != null) {
            try {
                LocalDate.parse(t.getDate());
            } catch (DateTimeParseException e) {
                errors.add("date must be a valid date in the format yyyy-MM-dd.");
            }
        }
        if (t.getErrorCode() != null && !ERROR_CODE.matcher(t.getErrorCode()).matches()) {
            errors.add("errorCode must be two digits (for example 51).");
        }

        // ---------- Part 2: consistency rules ----------
        String channel = t.getChannel();
        String method = t.getPaymentMethod();
        String type = t.getTransactionType();
        String status = t.getStatus();
        boolean physicalChannel = "ATM".equals(channel) || "POS".equals(channel);
        boolean remoteChannel = "ONLINE".equals(channel) || "MOBILE".equals(channel);

        if (t.getCustomerId() != null && !ref.customerExists(t.getCustomerId())) {
            errors.add("Customer " + t.getCustomerId() + " does not exist.");
        }
        if (t.getMerchantId() != null && !ref.merchantExists(t.getMerchantId())) {
            errors.add("Merchant " + t.getMerchantId() + " does not exist.");
        }

        // Rule 1: ATM and POS need a terminal, ONLINE and MOBILE must not have one
        if (physicalChannel && t.getTerminalId() == null) {
            errors.add("ATM/POS transactions must have a terminal.");
        }
        if (remoteChannel && t.getTerminalId() != null) {
            errors.add(channel + " transactions must not have a terminal.");
        }

        // Rules 2 to 5: the terminal must exist, be active, belong to the merchant and match the channel
        if (t.getTerminalId() != null) {
            Terminal terminal = ref.findTerminal(t.getTerminalId());
            if (terminal == null) {
                errors.add("Terminal " + t.getTerminalId() + " does not exist.");
            } else {
                if (!"active".equals(terminal.getStatus())) {
                    errors.add("Terminal " + terminal.getId() + " is inactive.");
                }
                if (t.getMerchantId() != null && !t.getMerchantId().equals(terminal.getMerchantId())) {
                    errors.add("Terminal " + terminal.getId() + " does not belong to merchant " + t.getMerchantId() + ".");
                }
                if (channel != null && !channel.equals(terminal.getType())) {
                    errors.add("Terminal type " + terminal.getType() + " does not match transaction channel " + channel + ".");
                }
            }
        }

        // Rule 6: channel / type / payment method combinations
        if ("ATM".equals(channel)) {
            if (type != null && !"WITHDRAWAL".equals(type)) {
                errors.add("ATM transactions must be WITHDRAWAL.");
            }
            if (method != null && !"BANK_CARD".equals(method)) {
                errors.add("ATM transactions must use BANK_CARD.");
            }
        }
        if ("WITHDRAWAL".equals(type) && channel != null && !"ATM".equals(channel)) {
            errors.add("WITHDRAWAL is only possible through the ATM channel.");
        }
        if ("POS".equals(channel)) {
            if (type != null && !"PURCHASE".equals(type)) {
                errors.add("POS transactions must be PURCHASE.");
            }
            if (method != null && "BANK_TRANSFER".equals(method)) {
                errors.add("POS transactions cannot use BANK_TRANSFER.");
            }
        }
        if ("TRANSFER".equals(type)) {
            if (method != null && !"BANK_TRANSFER".equals(method)) {
                errors.add("TRANSFER transactions must use BANK_TRANSFER.");
            }
            if (channel != null && !remoteChannel) {
                errors.add("TRANSFER is only possible through ONLINE or MOBILE.");
            }
        }
        if ("BANK_TRANSFER".equals(method) && type != null && !"TRANSFER".equals(type)) {
            errors.add("BANK_TRANSFER can only be used for TRANSFER transactions.");
        }

        // Rule 7: status and error code
        if ("declined".equals(status) && t.getErrorCode() == null) {
            errors.add("Declined transactions must have an error code.");
        }
        if (status != null && !"declined".equals(status) && t.getErrorCode() != null) {
            errors.add("Only declined transactions can have an error code.");
        }
        if (t.getErrorCode() != null && ERROR_CODE.matcher(t.getErrorCode()).matches()
                && !ref.errorCodeExists(t.getErrorCode())) {
            errors.add("Error code " + t.getErrorCode() + " is not defined.");
        }

        return errors;
    }

    private static void require(List<String> errors, String value, String field) {
        if (value == null || value.isBlank()) {
            errors.add(field + " is required.");
        }
    }

    private static String sorted(Set<String> values) {
        return new java.util.TreeSet<>(values).toString();
    }
}
