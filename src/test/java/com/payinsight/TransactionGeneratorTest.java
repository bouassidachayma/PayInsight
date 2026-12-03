package com.payinsight;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.payinsight.agent.TransactionGenerator;
import com.payinsight.model.Transaction;
import com.payinsight.validation.TransactionRules;
import com.payinsight.xml.PaymentDocument;
import com.payinsight.xml.XmlPaymentLoader;

import org.junit.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

/** The simulated channel agents must only produce transactions that the server accepts. No database needed. */
public class TransactionGeneratorTest {

    private TransactionGenerator generator(long seed, PaymentDocument data) {
        return new TransactionGenerator(new Random(seed), data.getCustomers(), data.getMerchants(),
                data.getTerminals(), data.getErrorCodes());
    }

    @Test
    public void everyGeneratedTransactionRespectsTheBusinessRules() throws Exception {
        PaymentDocument data = XmlPaymentLoader.load("data/payments.xml");
        TransactionGenerator generator = generator(42, data);

        for (String channel : new String[]{"ONLINE", "MOBILE", "ATM", "POS"}) {
            for (int i = 0; i < 1500; i++) {
                Transaction t = generator.generate(channel);
                assertNull("the server assigns the ID", t.getId());
                t.setId("TX999"); // placeholder, only so that the ID rule is satisfied
                List<String> errors = TransactionRules.validate(t, data);
                assertTrue(channel + " transaction broke the rules: " + errors, errors.isEmpty());
            }
        }
    }

    @Test
    public void allThreeStatusesAreProduced() throws Exception {
        PaymentDocument data = XmlPaymentLoader.load("data/payments.xml");
        TransactionGenerator generator = generator(7, data);
        Set<String> statuses = new HashSet<>();
        for (int i = 0; i < 500; i++) {
            statuses.add(generator.generate("POS").getStatus());
        }
        assertEquals(Set.of("approved", "declined", "pending"), statuses);
    }

    @Test
    public void inactiveTerminalsAreNeverUsed() throws Exception {
        PaymentDocument data = XmlPaymentLoader.load("data/payments.xml"); // T002 is inactive
        TransactionGenerator generator = generator(3, data);
        for (int i = 0; i < 800; i++) {
            assertFalse("T002".equals(generator.generate("POS").getTerminalId()));
        }
    }

    @Test
    public void sameSeedGivesSameSimulation() throws Exception {
        PaymentDocument data = XmlPaymentLoader.load("data/payments.xml");
        Transaction a = generator(99, data).generate("ONLINE");
        Transaction b = generator(99, data).generate("ONLINE");
        assertEquals(a.getAmount(), b.getAmount());
        assertEquals(a.getMerchantId(), b.getMerchantId());
        assertEquals(a.getStatus(), b.getStatus());
    }

    @Test
    public void atmIsSkippedWhenNoActiveAtmExists() throws Exception {
        PaymentDocument data = XmlPaymentLoader.load("data/payments.xml");
        data.getTerminals().removeIf(t -> "ATM".equals(t.getType()));
        assertFalse(generator(1, data).canGenerate("ATM"));
        assertTrue(generator(1, data).canGenerate("POS"));
    }
}
