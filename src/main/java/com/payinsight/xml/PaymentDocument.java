package com.payinsight.xml;

import com.payinsight.model.Customer;
import com.payinsight.model.ErrorCode;
import com.payinsight.model.Merchant;
import com.payinsight.model.Terminal;
import com.payinsight.model.Transaction;
import com.payinsight.validation.ReferenceData;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** The content of a payments.xml file as Java objects. Also serves as reference data for the rules. */
public class PaymentDocument implements ReferenceData {

    private final List<Customer> customers = new ArrayList<>();
    private final List<Merchant> merchants = new ArrayList<>();
    private final List<Terminal> terminals = new ArrayList<>();
    private final List<Transaction> transactions = new ArrayList<>();
    private final List<ErrorCode> errorCodes = new ArrayList<>();

    private final Map<String, Customer> customerIndex = new LinkedHashMap<>();
    private final Map<String, Merchant> merchantIndex = new LinkedHashMap<>();
    private final Map<String, Terminal> terminalIndex = new LinkedHashMap<>();
    private final Map<String, ErrorCode> errorIndex = new LinkedHashMap<>();

    public void add(Customer c) {
        customers.add(c);
        customerIndex.put(c.getId(), c);
    }

    public void add(Merchant m) {
        merchants.add(m);
        merchantIndex.put(m.getId(), m);
    }

    public void add(Terminal t) {
        terminals.add(t);
        terminalIndex.put(t.getId(), t);
    }

    public void add(Transaction t) {
        transactions.add(t);
    }

    public void add(ErrorCode e) {
        errorCodes.add(e);
        errorIndex.put(e.getCode(), e);
    }

    public List<Customer> getCustomers() { return customers; }
    public List<Merchant> getMerchants() { return merchants; }
    public List<Terminal> getTerminals() { return terminals; }
    public List<Transaction> getTransactions() { return transactions; }
    public List<ErrorCode> getErrorCodes() { return errorCodes; }

    @Override
    public boolean customerExists(String customerId) {
        return customerIndex.containsKey(customerId);
    }

    @Override
    public boolean merchantExists(String merchantId) {
        return merchantIndex.containsKey(merchantId);
    }

    @Override
    public Terminal findTerminal(String terminalId) {
        return terminalIndex.get(terminalId);
    }

    @Override
    public boolean errorCodeExists(String code) {
        return errorIndex.containsKey(code);
    }
}
