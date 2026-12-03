package com.payinsight.business;

import com.payinsight.config.AppSettings;
import com.payinsight.dao.AccountDao;
import com.payinsight.dao.CustomerDao;
import com.payinsight.dao.ErrorCodeDao;
import com.payinsight.dao.MerchantDao;
import com.payinsight.dao.TerminalDao;
import com.payinsight.dao.TransactionDao;
import com.payinsight.dao.TransactionFilter;
import com.payinsight.exception.ConflictException;
import com.payinsight.exception.NotFoundException;
import com.payinsight.exception.ValidationException;
import com.payinsight.model.ChannelStatistics;
import com.payinsight.model.Customer;
import com.payinsight.model.ErrorCode;
import com.payinsight.model.Merchant;
import com.payinsight.model.Terminal;
import com.payinsight.model.Transaction;
import com.payinsight.model.ValidationResult;
import com.payinsight.validation.EntityRules;
import com.payinsight.validation.ReferenceData;
import com.payinsight.validation.TransactionRules;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Business layer of PayInsight. Both the REST and the SOAP services call this class and nothing else:
 * it applies the validation rules, translates "not found" and conflicts, and talks to the DAOs.
 *
 * PayInsight records and monitors transactions. It never moves money and never handles bank credentials.
 */
public class PaymentBusinessService {

    private static final int ID_RETRIES = 5;

    private final TransactionDao transactionDao;
    private final CustomerDao customerDao;
    private final MerchantDao merchantDao;
    private final TerminalDao terminalDao;
    private final ErrorCodeDao errorCodeDao;
    private final AccountDao accountDao;
    private final boolean providerEnabled;
    private final ReferenceData reference;

    public PaymentBusinessService() {
        this(new TransactionDao(), new CustomerDao(), new MerchantDao(), new TerminalDao(), new ErrorCodeDao(), new AccountDao());
    }

    public PaymentBusinessService(TransactionDao transactionDao, CustomerDao customerDao,
                                  MerchantDao merchantDao, TerminalDao terminalDao, ErrorCodeDao errorCodeDao,
                                  AccountDao accountDao) {
        this.transactionDao = transactionDao;
        this.customerDao = customerDao;
        this.merchantDao = merchantDao;
        this.terminalDao = terminalDao;
        this.errorCodeDao = errorCodeDao;
        this.accountDao = accountDao;
        this.providerEnabled = AppSettings.getBoolean("demo.provider", true);
        this.reference = new DatabaseReferenceData();
    }

    // =====================================================================
    // Transactions
    // =====================================================================

    public List<Transaction> listTransactions(TransactionFilter filter) {
        if (filter != null) {
            List<String> errors = new ArrayList<>();
            if (filter.getChannel() != null && !TransactionRules.CHANNELS.contains(filter.getChannel())) {
                errors.add("channel filter must be one of ATM, MOBILE, ONLINE, POS.");
            }
            if (filter.getStatus() != null && !TransactionRules.STATUSES.contains(filter.getStatus())) {
                errors.add("status filter must be one of approved, declined, pending.");
            }
            if (filter.getMinAmount() != null && filter.getMinAmount().signum() < 0) {
                errors.add("minAmount cannot be negative.");
            }
            if (!errors.isEmpty()) {
                throw new ValidationException(errors);
            }
        }
        return transactionDao.findAll(filter);
    }

    public Transaction getTransaction(String id) {
        if (id == null || id.isBlank()) {
            throw new ValidationException("Transaction ID must not be empty.");
        }
        return transactionDao.findById(id.trim())
                .orElseThrow(() -> new NotFoundException("Transaction " + id.trim() + " not found."));
    }

    /**
     * Records a transaction. When no ID is supplied the server assigns the next free one, which is what
     * remote nodes (channel agents, the mobile app) should do so that they never collide with each other.
     */
    public Transaction createTransaction(Transaction transaction) {
        Transaction t = clean(transaction);
        if (t == null) {
            throw new ValidationException("A transaction is required.");
        }

        if (t.getId() != null) {
            failIfInvalid(checkTransaction(t));
            if (transactionDao.findById(t.getId()).isPresent()) {
                throw new ConflictException("Transaction " + t.getId() + " already exists.");
            }
            transactionDao.insert(t);
            return transactionDao.findById(t.getId()).orElse(t);
        }

        // Server-assigned ID. Concurrent nodes may pick the same number: retry with the next one.
        ConflictException last = null;
        for (int attempt = 0; attempt < ID_RETRIES; attempt++) {
            t.setId(transactionDao.nextId());
            failIfInvalid(checkTransaction(t));
            try {
                transactionDao.insert(t);
                return transactionDao.findById(t.getId()).orElse(t);
            } catch (ConflictException e) {
                last = e;
            }
        }
        throw last != null ? last : new ConflictException("Could not assign a transaction ID.");
    }

    public Transaction updateTransaction(String id, Transaction transaction) {
        if (transaction == null) {
            throw new ValidationException("A transaction is required.");
        }
        transaction.setId(id == null ? null : id.trim());
        Transaction t = clean(transaction);
        failIfInvalid(checkTransaction(t));
        if (!transactionDao.update(t)) {
            throw new NotFoundException("Transaction " + t.getId() + " not found.");
        }
        return transactionDao.findById(t.getId()).orElse(t);
    }

    public void deleteTransaction(String id) {
        if (!transactionDao.delete(id)) {
            throw new NotFoundException("Transaction " + id + " not found.");
        }
    }

    public int countTransactions() {
        return transactionDao.count();
    }

    /** Checks a transaction against every rule without saving it (the ID is optional here). */
    public ValidationResult validateTransaction(Transaction transaction) {
        Transaction t = clean(transaction);
        if (t != null && t.getId() == null) {
            t.setId("TX000"); // only used for this check: the real ID is assigned when the transaction is recorded
        }
        List<String> errors = checkTransaction(t);
        ValidationResult result = new ValidationResult();
        result.setValid(errors.isEmpty());
        result.setErrors(errors);
        return result;
    }

    /** Figures per channel; the four channels are always present, even with zero transactions. */
    public List<ChannelStatistics> channelStatistics() {
        Map<String, ChannelStatistics> byChannel = new TreeMap<>();
        for (String channel : TransactionRules.CHANNELS) {
            ChannelStatistics empty = new ChannelStatistics();
            empty.setChannel(channel);
            empty.setApprovedAmount(BigDecimal.ZERO.setScale(2));
            byChannel.put(channel, empty);
        }
        for (ChannelStatistics s : transactionDao.channelStatistics()) {
            byChannel.put(s.getChannel(), s);
        }
        return new ArrayList<>(byChannel.values());
    }

    // =====================================================================
    // Customer self-service (mobile application)
    // =====================================================================

    /** The transactions of ONE customer: the caller passes the customer id taken from the authenticated session. */
    public List<Transaction> listCustomerTransactions(String customerId, String status) {
        return listTransactions(new TransactionFilter().customerId(customerId).status(status));
    }

    /**
     * A wallet payment made from the mobile application. The customer only chooses the merchant and the amount;
     * channel, method, type, currency, date and outcome are decided here, never by the client.
     */
    public Transaction createMobilePayment(String customerId, String merchantId, BigDecimal amount) {
        PaymentProviderSimulator.Decision decision = PaymentProviderSimulator.decide(amount, providerEnabled);
        Transaction t = new Transaction();
        t.setCustomerId(customerId);
        t.setMerchantId(merchantId);
        t.setChannel("MOBILE");
        t.setPaymentMethod("DIGITAL_WALLET");
        t.setTransactionType("PURCHASE");
        t.setAmount(amount);
        t.setCurrency("TND");
        t.setDate(LocalDate.now().toString());
        t.setStatus(decision.status);
        t.setErrorCode(decision.errorCode);
        return createTransaction(t); // same rules and server-assigned ID as every other channel
    }

    // =====================================================================
    // Customers
    // =====================================================================

    public List<Customer> listCustomers() {
        return customerDao.findAll();
    }

    public Customer getCustomer(String id) {
        return customerDao.findById(id).orElseThrow(() -> new NotFoundException("Customer " + id + " not found."));
    }

    public Customer createCustomer(Customer customer) {
        trim(customer);
        failIfInvalid(EntityRules.validate(customer));
        if (customerDao.findById(customer.getId()).isPresent()) {
            throw new ConflictException("Customer " + customer.getId() + " already exists.");
        }
        customerDao.insert(customer);
        return getCustomer(customer.getId());
    }

    public Customer updateCustomer(String id, Customer customer) {
        if (customer == null) {
            throw new ValidationException("A customer is required.");
        }
        customer.setId(id);
        trim(customer);
        failIfInvalid(EntityRules.validate(customer));
        if (!customerDao.update(customer)) {
            throw new NotFoundException("Customer " + id + " not found.");
        }
        return getCustomer(id);
    }

    public void deleteCustomer(String id) {
        if (!transactionDao.findAll(new TransactionFilter().customerId(id)).isEmpty()) {
            throw new ConflictException("Customer " + id + " cannot be deleted: transactions still reference it.");
        }
        accountDao.deleteByCustomerId(id); // the customer's login goes with the customer
        try {
            if (!customerDao.delete(id)) {
                throw new NotFoundException("Customer " + id + " not found.");
            }
        } catch (ConflictException e) {
            throw new ConflictException("Customer " + id + " cannot be deleted: other records still reference it.");
        }
    }

    // =====================================================================
    // Merchants
    // =====================================================================

    public List<Merchant> listMerchants() {
        return merchantDao.findAll();
    }

    public Merchant getMerchant(String id) {
        return merchantDao.findById(id).orElseThrow(() -> new NotFoundException("Merchant " + id + " not found."));
    }

    public Merchant createMerchant(Merchant merchant) {
        trim(merchant);
        failIfInvalid(EntityRules.validate(merchant));
        if (merchantDao.findById(merchant.getId()).isPresent()) {
            throw new ConflictException("Merchant " + merchant.getId() + " already exists.");
        }
        merchantDao.insert(merchant);
        return getMerchant(merchant.getId());
    }

    public Merchant updateMerchant(String id, Merchant merchant) {
        if (merchant == null) {
            throw new ValidationException("A merchant is required.");
        }
        merchant.setId(id);
        trim(merchant);
        failIfInvalid(EntityRules.validate(merchant));
        if (!merchantDao.update(merchant)) {
            throw new NotFoundException("Merchant " + id + " not found.");
        }
        return getMerchant(id);
    }

    public void deleteMerchant(String id) {
        try {
            if (!merchantDao.delete(id)) {
                throw new NotFoundException("Merchant " + id + " not found.");
            }
        } catch (ConflictException e) {
            throw new ConflictException("Merchant " + id + " cannot be deleted: terminals or transactions still reference it.");
        }
    }

    // =====================================================================
    // Terminals
    // =====================================================================

    public List<Terminal> listTerminals() {
        return terminalDao.findAll();
    }

    public Terminal getTerminal(String id) {
        return terminalDao.findById(id).orElseThrow(() -> new NotFoundException("Terminal " + id + " not found."));
    }

    public Terminal createTerminal(Terminal terminal) {
        trim(terminal);
        failIfInvalid(EntityRules.validate(terminal, reference));
        if (terminalDao.findById(terminal.getId()).isPresent()) {
            throw new ConflictException("Terminal " + terminal.getId() + " already exists.");
        }
        terminalDao.insert(terminal);
        return getTerminal(terminal.getId());
    }

    public Terminal updateTerminal(String id, Terminal terminal) {
        if (terminal == null) {
            throw new ValidationException("A terminal is required.");
        }
        terminal.setId(id);
        trim(terminal);
        failIfInvalid(EntityRules.validate(terminal, reference));
        if (!terminalDao.update(terminal)) {
            throw new NotFoundException("Terminal " + id + " not found.");
        }
        return getTerminal(id);
    }

    public void deleteTerminal(String id) {
        try {
            if (!terminalDao.delete(id)) {
                throw new NotFoundException("Terminal " + id + " not found.");
            }
        } catch (ConflictException e) {
            throw new ConflictException("Terminal " + id + " cannot be deleted: transactions still reference it.");
        }
    }

    // =====================================================================
    // Error codes (read-only reference data)
    // =====================================================================

    public List<ErrorCode> listErrorCodes() {
        return errorCodeDao.findAll();
    }

    // =====================================================================
    // Helpers
    // =====================================================================

    private List<String> checkTransaction(Transaction t) {
        return TransactionRules.validate(t, reference);
    }

    private static void failIfInvalid(List<String> errors) {
        if (!errors.isEmpty()) {
            throw new ValidationException(errors);
        }
    }

    /** Trims text fields and turns blank values into null. Works on a copy so callers keep their object. */
    private static Transaction clean(Transaction source) {
        if (source == null) {
            return null;
        }
        Transaction t = new Transaction();
        t.setId(blankToNull(source.getId()));
        t.setCustomerId(blankToNull(source.getCustomerId()));
        t.setMerchantId(blankToNull(source.getMerchantId()));
        t.setChannel(blankToNull(source.getChannel()));
        t.setPaymentMethod(blankToNull(source.getPaymentMethod()));
        t.setTransactionType(blankToNull(source.getTransactionType()));
        t.setTerminalId(blankToNull(source.getTerminalId()));
        t.setAmount(source.getAmount());
        t.setCurrency(blankToNull(source.getCurrency()));
        t.setDate(blankToNull(source.getDate()));
        t.setStatus(blankToNull(source.getStatus()));
        t.setErrorCode(blankToNull(source.getErrorCode()));
        return t;
    }

    private static void trim(Customer c) {
        if (c != null) {
            c.setId(blankToNull(c.getId()));
            c.setName(blankToNull(c.getName()));
            c.setEmail(blankToNull(c.getEmail()));
            c.setCountry(blankToNull(c.getCountry()));
        }
    }

    private static void trim(Merchant m) {
        if (m != null) {
            m.setId(blankToNull(m.getId()));
            m.setName(blankToNull(m.getName()));
            m.setCategory(blankToNull(m.getCategory()));
            m.setCountry(blankToNull(m.getCountry()));
        }
    }

    private static void trim(Terminal t) {
        if (t != null) {
            t.setId(blankToNull(t.getId()));
            t.setMerchantId(blankToNull(t.getMerchantId()));
            t.setType(blankToNull(t.getType()));
            t.setLocation(blankToNull(t.getLocation()));
            t.setStatus(blankToNull(t.getStatus()));
        }
    }

    private static String blankToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    /** Reference data backed by the MySQL database. */
    private class DatabaseReferenceData implements ReferenceData {

        @Override
        public boolean customerExists(String customerId) {
            return customerDao.findById(customerId).isPresent();
        }

        @Override
        public boolean merchantExists(String merchantId) {
            return merchantDao.findById(merchantId).isPresent();
        }

        @Override
        public Terminal findTerminal(String terminalId) {
            return terminalDao.findById(terminalId).orElse(null);
        }

        @Override
        public boolean errorCodeExists(String code) {
            return errorCodeDao.exists(code);
        }
    }
}
