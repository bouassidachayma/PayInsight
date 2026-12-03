package com.payinsight;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.payinsight.xml.XmlPaymentLoader;

import org.junit.Test;
import org.w3c.dom.Document;

import javax.xml.xpath.XPathConstants;
import javax.xml.xpath.XPathFactory;
import java.util.List;

/** Part A1: XML, XSD and XPath. These tests need no database. */
public class XmlValidationTest {

    private static final String XML = "data/payments.xml";
    private static final String XSD = "data/payments.xsd";

    @Test
    public void validXmlConformsToXsd() {
        assertNull(Main.validateAgainstSchema(XML, XSD));
    }

    @Test
    public void invalidValuesAreRejectedByXsd() {
        String problem = Main.validateAgainstSchema("data/invalid/payments-invalid-schema.xml", XSD);
        assertNotNull("XSD must reject channel CASH and a negative amount", problem);
    }

    @Test
    public void validXmlPassesBusinessRules() throws Exception {
        assertTrue(Main.businessErrors(XML).isEmpty());
    }

    @Test
    public void xmlThatIsValidForXsdCanStillBreakBusinessRules() throws Exception {
        String invalid = "data/invalid/payments-invalid-business.xml";
        assertNull("The file is valid for the XSD", Main.validateAgainstSchema(invalid, XSD));

        List<String> errors = Main.businessErrors(invalid);
        assertTrue(errors.contains("TX002: Terminal T002 is inactive."));
        assertTrue(errors.contains("TX002: Declined transactions must have an error code."));
        assertTrue(errors.contains("TX004: ATM/POS transactions must have a terminal."));
        assertEquals(3, errors.size());
    }

    @Test
    public void xpathCountsTransactionsPerChannel() throws Exception {
        Document document = XmlPaymentLoader.parse(XML);
        double all = (Double) XPathFactory.newInstance().newXPath().evaluate(
                "count(/paymentSystem/transactions/transaction)", document, XPathConstants.NUMBER);
        double atm = (Double) XPathFactory.newInstance().newXPath().evaluate(
                "count(/paymentSystem/transactions/transaction[channel='ATM'])", document, XPathConstants.NUMBER);
        assertEquals(14, (int) all);
        assertEquals(3, (int) atm);
    }
}
