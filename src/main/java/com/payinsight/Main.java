package com.payinsight;

import com.payinsight.xml.PaymentBusinessValidator;
import com.payinsight.xml.PaymentDocument;
import com.payinsight.xml.XmlPaymentLoader;
import com.payinsight.xml.XmlResourceUtil;

import org.w3c.dom.Document;
import org.w3c.dom.NodeList;

import javax.xml.XMLConstants;
import javax.xml.transform.stream.StreamSource;
import javax.xml.validation.Schema;
import javax.xml.validation.SchemaFactory;
import javax.xml.validation.Validator;
import javax.xml.xpath.XPath;
import javax.xml.xpath.XPathConstants;
import javax.xml.xpath.XPathFactory;
import java.io.InputStream;
import java.util.List;

/**
 * XML demonstration (part A1): XSD validation, business validation, XPath queries.
 *
 * Usage: Main [xmlPath] [xsdPath]
 * Default files: data/payments.xml and data/payments.xsd (found in src/main/resources).
 */
public class Main {

    public static void main(String[] args) {

        String xmlPath = args.length > 0 ? args[0] : "data/payments.xml";
        String xsdPath = args.length > 1 ? args[1] : "data/payments.xsd";

        System.out.println("===== 1. XSD VALIDATION =====");
        if (!validateXML(xmlPath, xsdPath)) {
            return;
        }

        System.out.println("\n===== 2. BUSINESS VALIDATION =====");
        if (!validateBusinessRules(xmlPath)) {
            System.out.println("\nXPath queries skipped because business validation failed.");
            return;
        }

        System.out.println("\n===== 3. XPATH QUERIES =====");
        executeXPathQueries(xmlPath);
    }

    // ---------------------------------------------------------------------
    // 1. XSD validation
    // ---------------------------------------------------------------------

    /** Returns null when the XML is valid, otherwise the first validation message. */
    public static String validateAgainstSchema(String xmlPath, String xsdPath) {
        try (InputStream xmlStream = XmlResourceUtil.open(xmlPath);
             InputStream xsdStream = XmlResourceUtil.open(xsdPath)) {

            SchemaFactory factory = SchemaFactory.newInstance(XMLConstants.W3C_XML_SCHEMA_NS_URI);
            Schema schema = factory.newSchema(new StreamSource(xsdStream));
            Validator validator = schema.newValidator();
            validator.validate(new StreamSource(xmlStream));
            return null;

        } catch (Exception e) {
            return e.getMessage();
        }
    }

    public static boolean validateXML(String xmlPath, String xsdPath) {
        String problem = validateAgainstSchema(xmlPath, xsdPath);
        if (problem == null) {
            System.out.println("XML validation successful: " + xmlPath + " conforms to " + xsdPath);
            return true;
        }
        System.out.println("XML validation failed: " + problem);
        return false;
    }

    // ---------------------------------------------------------------------
    // 2. Business validation (rules that XSD 1.0 cannot express)
    // ---------------------------------------------------------------------

    public static List<String> businessErrors(String xmlPath) throws Exception {
        PaymentDocument document = XmlPaymentLoader.load(xmlPath);
        return PaymentBusinessValidator.validate(document);
    }

    public static boolean validateBusinessRules(String xmlPath) {
        try {
            List<String> errors = businessErrors(xmlPath);
            if (errors.isEmpty()) {
                System.out.println("Business validation successful!");
                return true;
            }
            System.out.println("Business validation failed:");
            for (String error : errors) {
                System.out.println("- " + error);
            }
            return false;
        } catch (Exception e) {
            System.out.println("Business validation error: " + e.getMessage());
            return false;
        }
    }

    // ---------------------------------------------------------------------
    // 3. XPath queries
    // ---------------------------------------------------------------------

    public static void executeXPathQueries(String xmlPath) {
        try {
            Document document = XmlPaymentLoader.parse(xmlPath);
            XPath xpath = XPathFactory.newInstance().newXPath();

            final String T = "/paymentSystem/transactions/transaction";

            // ----- Basic queries -----
            nodes(xpath, document, "/paymentSystem/merchants/merchant/name", "Merchant names");
            nodes(xpath, document, "/paymentSystem/terminals/terminal[status='active']/@id", "Active terminal IDs");
            nodes(xpath, document, T + "[status='approved']/@id", "Approved transaction IDs");
            nodes(xpath, document, T + "[amount > 100]/@id", "Transactions above 100 TND");
            nodes(xpath, document, T + "[status='declined']/@id", "Declined transaction IDs");
            nodes(xpath, document, T + "[status='pending']/@id", "Pending transaction IDs");
            nodes(xpath, document, "/paymentSystem/errorCodes/error[@code='51']/description", "Description of error code 51");

            // ----- Multi-channel queries -----
            for (String channel : new String[]{"ONLINE", "MOBILE", "ATM", "POS"}) {
                nodes(xpath, document, T + "[channel='" + channel + "']/@id", channel + " transactions");
            }
            for (String method : new String[]{"BANK_CARD", "DIGITAL_WALLET", "BANK_TRANSFER"}) {
                nodes(xpath, document, T + "[paymentMethod='" + method + "']/@id", method + " transactions");
            }
            nodes(xpath, document, T + "[channel='ATM' or channel='POS']/@id", "Transactions made through physical terminals (ATM/POS)");

            // ----- Monitoring / aggregate queries -----
            scalar(xpath, document, "count(" + T + ")", "Total number of transactions");
            scalar(xpath, document, "count(" + T + "[status='declined'])", "Number of declined transactions");
            for (String channel : new String[]{"ONLINE", "MOBILE", "ATM", "POS"}) {
                scalar(xpath, document,
                        "sum(" + T + "[channel='" + channel + "' and status='approved']/amount)",
                        "Approved amount (TND) on " + channel);
            }
            nodes(xpath, document, T + "[not(amount < ../transaction/amount)]/@id", "Transaction with the largest amount");
            nodes(xpath, document,
                    T + "[errorCode = /paymentSystem/errorCodes/error[severity='high']/@code]/@id",
                    "Transactions declined with a HIGH severity error");
            nodes(xpath, document,
                    "/paymentSystem/customers/customer[@id = " + T + "[status='declined']/customerId]/name",
                    "Customers with at least one declined transaction");
            nodes(xpath, document,
                    "/paymentSystem/terminals/terminal[merchantId = /paymentSystem/merchants/merchant[name='TechStore']/@id]/@id",
                    "Terminals owned by TechStore");

        } catch (Exception e) {
            System.out.println("XPath error: " + e.getMessage());
            e.printStackTrace();
        }
    }

    private static void nodes(XPath xpath, Document document, String expression, String title) throws Exception {
        System.out.println("\n" + title + "   [" + expression + "]");
        NodeList list = (NodeList) xpath.evaluate(expression, document, XPathConstants.NODESET);
        if (list.getLength() == 0) {
            System.out.println("  No results found.");
        }
        for (int i = 0; i < list.getLength(); i++) {
            System.out.println("  - " + list.item(i).getTextContent().trim());
        }
    }

    private static void scalar(XPath xpath, Document document, String expression, String title) throws Exception {
        System.out.println("\n" + title + "   [" + expression + "]");
        String value = (String) xpath.evaluate(expression, document, XPathConstants.STRING);
        System.out.println("  = " + value);
    }
}
