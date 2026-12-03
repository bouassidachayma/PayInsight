package com.payinsight.agent;

import com.payinsight.model.Customer;
import com.payinsight.model.ErrorCode;
import com.payinsight.model.Merchant;
import com.payinsight.model.Terminal;
import com.payinsight.model.Transaction;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Produces realistic simulated transactions for one payment channel.
 *
 * Every transaction respects the business rules (ATM -> withdrawal with a bank card on an active ATM of the
 * merchant, POS -> purchase on an active POS, ONLINE/MOBILE -> no terminal...). The transaction has no ID:
 * the server assigns it. This class contains no network code, so it can be tested on its own.
 */
public class TransactionGenerator {

    private static final int[] ATM_AMOUNTS = {20, 50, 100, 150, 200, 300, 400, 500};

    private final Random random;
    private final List<Customer> customers;
    private final List<Merchant> merchants;
    private final List<Terminal> terminals;
    private final List<ErrorCode> errorCodes;

    public TransactionGenerator(Random random, List<Customer> customers, List<Merchant> merchants,
                                List<Terminal> terminals, List<ErrorCode> errorCodes) {
        this.random = random;
        this.customers = customers;
        this.merchants = merchants;
        this.terminals = terminals;
        this.errorCodes = errorCodes;
    }

    /** True when the reference data allows generating a transaction for this channel. */
    public boolean canGenerate(String channel) {
        if (customers.isEmpty() || merchants.isEmpty()) {
            return false;
        }
        if ("ATM".equals(channel) || "POS".equals(channel)) {
            return !activeTerminals(channel).isEmpty();
        }
        return "ONLINE".equals(channel) || "MOBILE".equals(channel);
    }

    public Transaction generate(String channel) {
        if (!canGenerate(channel)) {
            throw new IllegalStateException("Cannot generate a " + channel + " transaction with the available reference data.");
        }

        Transaction t = new Transaction();
        t.setCustomerId(pick(customers).getId());
        t.setChannel(channel);
        t.setCurrency("TND");
        t.setDate(LocalDate.now().toString());

        switch (channel) {
            case "ATM": {
                Terminal terminal = pick(activeTerminals("ATM"));
                t.setTerminalId(terminal.getId());
                t.setMerchantId(terminal.getMerchantId());
                t.setPaymentMethod("BANK_CARD");
                t.setTransactionType("WITHDRAWAL");
                t.setAmount(BigDecimal.valueOf(ATM_AMOUNTS[random.nextInt(ATM_AMOUNTS.length)]).setScale(2));
                break;
            }
            case "POS": {
                Terminal terminal = pick(activeTerminals("POS"));
                t.setTerminalId(terminal.getId());
                t.setMerchantId(terminal.getMerchantId());
                t.setPaymentMethod(random.nextInt(100) < 75 ? "BANK_CARD" : "DIGITAL_WALLET");
                t.setTransactionType("PURCHASE");
                t.setAmount(randomAmount(5, 800));
                break;
            }
            case "ONLINE": {
                t.setMerchantId(pick(merchants).getId());
                if (random.nextInt(100) < 15) {
                    t.setPaymentMethod("BANK_TRANSFER");
                    t.setTransactionType("TRANSFER");
                    t.setAmount(randomAmount(50, 1000));
                } else {
                    t.setPaymentMethod(random.nextInt(100) < 80 ? "BANK_CARD" : "DIGITAL_WALLET");
                    t.setTransactionType("PURCHASE");
                    t.setAmount(randomAmount(10, 1500));
                }
                break;
            }
            default: { // MOBILE
                t.setMerchantId(pick(merchants).getId());
                if (random.nextInt(100) < 10) {
                    t.setPaymentMethod("BANK_TRANSFER");
                    t.setTransactionType("TRANSFER");
                    t.setAmount(randomAmount(20, 500));
                } else {
                    t.setPaymentMethod("DIGITAL_WALLET");
                    t.setTransactionType("PURCHASE");
                    t.setAmount(randomAmount(2, 300));
                }
                break;
            }
        }

        // Simulated outcome, as reported by the (simulated) payment provider.
        int roll = random.nextInt(100);
        if (roll < 80 || errorCodes.isEmpty()) {
            t.setStatus(roll < 80 ? "approved" : "pending");
        } else if (roll < 95) {
            t.setStatus("declined");
            t.setErrorCode(pick(errorCodes).getCode());
        } else {
            t.setStatus("pending");
        }
        return t;
    }

    private List<Terminal> activeTerminals(String type) {
        List<Terminal> result = new ArrayList<>();
        for (Terminal terminal : terminals) {
            if (type.equals(terminal.getType()) && "active".equals(terminal.getStatus())) {
                result.add(terminal);
            }
        }
        return result;
    }

    private BigDecimal randomAmount(int min, int max) {
        long cents = min * 100L + (long) (random.nextDouble() * (max - min) * 100);
        return BigDecimal.valueOf(cents, 2);
    }

    private <T> T pick(List<T> list) {
        return list.get(random.nextInt(list.size()));
    }
}
