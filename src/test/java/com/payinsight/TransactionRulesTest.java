package com.payinsight;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import com.payinsight.model.Transaction;
import com.payinsight.validation.TransactionRules;
import com.payinsight.xml.PaymentDocument;
import com.payinsight.xml.XmlPaymentLoader;

import org.junit.Test;

import java.math.BigDecimal;
import java.util.List;

/** Business rules shared by XML, REST and SOAP. They run on the sample XML data, so no database is needed. */
public class TransactionRulesTest {

    private final PaymentDocument reference = load();

    private static PaymentDocument load() {
        try {
            return XmlPaymentLoader.load("data/payments.xml");
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    // ---- helpers: a valid ONLINE purchase and a valid POS purchase ----

    private Transaction online() {
        Transaction t = new Transaction();
        t.setId("TX100");
        t.setCustomerId("C001");
        t.setMerchantId("M001");
        t.setChannel("ONLINE");
        t.setPaymentMethod("BANK_CARD");
        t.setTransactionType("PURCHASE");
        t.setAmount(new BigDecimal("99.90"));
        t.setCurrency("TND");
        t.setDate("2026-12-01");
        t.setStatus("approved");
        return t;
    }

    private Transaction pos() {
        Transaction t = online();
        t.setChannel("POS");
        t.setTerminalId("T001");
        return t;
    }

    private List<String> check(Transaction t) {
        return TransactionRules.validate(t, reference);
    }

    private void assertRejected(Transaction t, String expectedMessage) {
        List<String> errors = check(t);
        assertTrue("Expected \"" + expectedMessage + "\" but got " + errors, errors.contains(expectedMessage));
    }

    // ---- accepted transactions ----

    @Test
    public void validOnlineTransactionIsAccepted() {
        assertEquals(List.of(), check(online()));
    }

    @Test
    public void validPosTransactionIsAccepted() {
        assertEquals(List.of(), check(pos()));
    }

    // ---- format rules ----

    @Test
    public void unknownChannelIsRejected() {
        Transaction t = online();
        t.setChannel("CASH");
        assertRejected(t, "channel must be one of [ATM, MOBILE, ONLINE, POS].");
    }

    @Test
    public void zeroOrNegativeAmountIsRejected() {
        Transaction t = online();
        t.setAmount(new BigDecimal("-5"));
        assertRejected(t, "amount must be greater than zero.");
    }

    @Test
    public void amountWithThreeDecimalsIsRejected() {
        Transaction t = online();
        t.setAmount(new BigDecimal("10.123"));
        assertRejected(t, "amount cannot have more than 2 decimals.");
    }

    @Test
    public void invalidDateIsRejected() {
        Transaction t = online();
        t.setDate("2026-13-45");
        assertRejected(t, "date must be a valid date in the format yyyy-MM-dd.");
    }

    @Test
    public void wrongCurrencyIsRejected() {
        Transaction t = online();
        t.setCurrency("EUR");
        assertRejected(t, "currency must be TND.");
    }

    @Test
    public void missingFieldsAreAllReported() {
        List<String> errors = check(new Transaction());
        assertTrue(errors.contains("id is required."));
        assertTrue(errors.contains("channel is required."));
        assertTrue(errors.contains("amount is required."));
    }

    // ---- references ----

    @Test
    public void unknownCustomerAndMerchantAreRejected() {
        Transaction t = online();
        t.setCustomerId("C999");
        t.setMerchantId("M999");
        assertRejected(t, "Customer C999 does not exist.");
        assertRejected(t, "Merchant M999 does not exist.");
    }

    // ---- channel / terminal rules ----

    @Test
    public void posWithoutTerminalIsRejected() {
        Transaction t = pos();
        t.setTerminalId(null);
        assertRejected(t, "ATM/POS transactions must have a terminal.");
    }

    @Test
    public void onlineWithTerminalIsRejected() {
        Transaction t = online();
        t.setTerminalId("T001");
        assertRejected(t, "ONLINE transactions must not have a terminal.");
    }

    @Test
    public void inactiveTerminalIsRejected() {
        Transaction t = pos();
        t.setMerchantId("M002");
        t.setTerminalId("T002");
        assertRejected(t, "Terminal T002 is inactive.");
    }

    @Test
    public void terminalOfAnotherMerchantIsRejected() {
        Transaction t = pos();
        t.setTerminalId("T004");
        assertRejected(t, "Terminal T004 does not belong to merchant M001.");
    }

    @Test
    public void atmTerminalOnPosChannelIsRejected() {
        Transaction t = pos();
        t.setTerminalId("T003");
        assertRejected(t, "Terminal type ATM does not match transaction channel POS.");
    }

    @Test
    public void unknownTerminalIsRejected() {
        Transaction t = pos();
        t.setTerminalId("T999");
        assertRejected(t, "Terminal T999 does not exist.");
    }

    // ---- channel / type / method combinations ----

    @Test
    public void atmMustBeWithdrawalWithBankCard() {
        Transaction t = online();
        t.setChannel("ATM");
        t.setTerminalId("T003");
        t.setPaymentMethod("DIGITAL_WALLET");
        assertRejected(t, "ATM transactions must be WITHDRAWAL.");
        assertRejected(t, "ATM transactions must use BANK_CARD.");
    }

    @Test
    public void withdrawalOutsideAtmIsRejected() {
        Transaction t = online();
        t.setTransactionType("WITHDRAWAL");
        assertRejected(t, "WITHDRAWAL is only possible through the ATM channel.");
    }

    @Test
    public void transferRequiresBankTransferMethod() {
        Transaction t = online();
        t.setTransactionType("TRANSFER");
        assertRejected(t, "TRANSFER transactions must use BANK_TRANSFER.");
    }

    @Test
    public void bankTransferCannotBeAPurchase() {
        Transaction t = online();
        t.setPaymentMethod("BANK_TRANSFER");
        assertRejected(t, "BANK_TRANSFER can only be used for TRANSFER transactions.");
    }

    // ---- status and error code ----

    @Test
    public void declinedWithoutErrorCodeIsRejected() {
        Transaction t = online();
        t.setStatus("declined");
        assertRejected(t, "Declined transactions must have an error code.");
    }

    @Test
    public void approvedWithErrorCodeIsRejected() {
        Transaction t = online();
        t.setErrorCode("51");
        assertRejected(t, "Only declined transactions can have an error code.");
    }

    @Test
    public void undefinedErrorCodeIsRejected() {
        Transaction t = online();
        t.setStatus("declined");
        t.setErrorCode("77");
        assertRejected(t, "Error code 77 is not defined.");
    }

    @Test
    public void declinedWithKnownErrorCodeIsAccepted() {
        Transaction t = online();
        t.setStatus("declined");
        t.setErrorCode("51");
        assertEquals(List.of(), check(t));
    }
}
