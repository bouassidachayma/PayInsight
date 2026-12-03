package com.payinsight;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import com.payinsight.business.PaymentBusinessService;
import com.payinsight.config.DatabaseConnection;
import com.payinsight.dao.TransactionFilter;
import com.payinsight.exception.ConflictException;
import com.payinsight.exception.NotFoundException;
import com.payinsight.exception.ValidationException;
import com.payinsight.model.ChannelStatistics;
import com.payinsight.model.Customer;
import com.payinsight.model.Transaction;

import org.junit.Assume;
import org.junit.Before;
import org.junit.Test;

import java.math.BigDecimal;

/**
 * Integration tests of the business layer on MySQL (create the database first with database/payinsight.sql).
 * When MySQL is not reachable the tests are skipped instead of failing.
 */
public class PaymentBusinessServiceDbTest {

    private static final String TEST_ID = "TX990";

    private PaymentBusinessService service;

    @Before
    public void setUp() {
        Assume.assumeTrue("MySQL is not available: database tests skipped", DatabaseConnection.isAvailable());
        service = new PaymentBusinessService();
        try {
            service.deleteTransaction(TEST_ID);
        } catch (NotFoundException ignored) {
            // nothing to clean
        }
    }

    private Transaction sample() {
        Transaction t = new Transaction();
        t.setId(TEST_ID);
        t.setCustomerId("C001");
        t.setMerchantId("M001");
        t.setChannel("ONLINE");
        t.setPaymentMethod("BANK_CARD");
        t.setTransactionType("PURCHASE");
        t.setAmount(new BigDecimal("100.00"));
        t.setCurrency("TND");
        t.setDate("2026-12-01");
        t.setStatus("approved");
        return t;
    }

    @Test
    public void completeCrudCycleOnTransactions() {
        try {
            // CREATE
            Transaction created = service.createTransaction(sample());
            assertEquals(0, new BigDecimal("100.00").compareTo(created.getAmount()));

            // READ
            assertEquals("approved", service.getTransaction(TEST_ID).getStatus());

            // UPDATE
            Transaction change = sample();
            change.setAmount(new BigDecimal("200.50"));
            change.setStatus("pending");
            Transaction updated = service.updateTransaction(TEST_ID, change);
            assertEquals(0, new BigDecimal("200.50").compareTo(updated.getAmount()));
            assertEquals("pending", updated.getStatus());

            // DELETE
            service.deleteTransaction(TEST_ID);
            try {
                service.getTransaction(TEST_ID);
                fail("The transaction should have been deleted");
            } catch (NotFoundException expected) {
                // ok
            }
        } finally {
            try {
                service.deleteTransaction(TEST_ID);
            } catch (NotFoundException ignored) {
                // already deleted
            }
        }
    }

    @Test
    public void serverAssignsAnIdWhenNoneIsGiven() {
        Transaction t = sample();
        t.setId(null);
        Transaction created = service.createTransaction(t);
        try {
            assertNotNull(created.getId());
            assertTrue("ID should look like TX015: " + created.getId(), created.getId().matches("TX[0-9]{3,}"));
            assertEquals("approved", service.getTransaction(created.getId()).getStatus());
        } finally {
            service.deleteTransaction(created.getId());
        }
    }

    @Test(expected = ValidationException.class)
    public void invalidTransactionIsRefused() {
        Transaction t = sample();
        t.setChannel("ATM"); // ATM without terminal
        service.createTransaction(t);
    }

    @Test(expected = ConflictException.class)
    public void duplicateIdIsRefused() {
        Transaction t = sample();
        t.setId("TX001"); // exists in the sample data
        service.createTransaction(t);
    }

    @Test(expected = NotFoundException.class)
    public void unknownTransactionIsNotFound() {
        service.getTransaction("TX999");
    }

    @Test(expected = ValidationException.class)
    public void negativeMinimumAmountIsRefused() {
        service.listTransactions(new TransactionFilter().minAmount(new BigDecimal("-1")));
    }

    @Test(expected = ConflictException.class)
    public void customerWithTransactionsCannotBeDeleted() {
        service.deleteCustomer("C001");
    }

    @Test
    public void customerCrudCycle() {
        Customer c = new Customer();
        c.setId("C990");
        c.setName("Test Customer");
        c.setEmail("test.customer@example.com");
        c.setCountry("Tunisia");
        try {
            try {
                service.deleteCustomer("C990");
            } catch (NotFoundException ignored) {
                // nothing to clean
            }
            assertNotNull(service.createCustomer(c));
            c.setName("Renamed");
            assertEquals("Renamed", service.updateCustomer("C990", c).getName());
        } finally {
            try {
                service.deleteCustomer("C990");
            } catch (NotFoundException ignored) {
                // already deleted
            }
        }
    }

    @Test
    public void statisticsAlwaysContainTheFourChannels() {
        assertEquals(4, service.channelStatistics().size());
        int total = 0;
        for (ChannelStatistics s : service.channelStatistics()) {
            total += s.getTransactionCount();
        }
        assertEquals(service.countTransactions(), total);
        assertTrue(total >= 0);
    }
}
