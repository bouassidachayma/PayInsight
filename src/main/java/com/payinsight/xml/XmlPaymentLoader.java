package com.payinsight.xml;

import com.payinsight.model.Customer;
import com.payinsight.model.ErrorCode;
import com.payinsight.model.Merchant;
import com.payinsight.model.Terminal;
import com.payinsight.model.Transaction;

import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import java.io.InputStream;
import java.math.BigDecimal;

/** Reads payments.xml (DOM) into a {@link PaymentDocument}. */
public final class XmlPaymentLoader {

    private XmlPaymentLoader() {
    }

    /** Parses the XML into a DOM document (DOCTYPE is refused to prevent XXE attacks). */
    public static Document parse(String xmlPath) throws Exception {
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
        DocumentBuilder builder = factory.newDocumentBuilder();
        try (InputStream in = XmlResourceUtil.open(xmlPath)) {
            return builder.parse(in);
        }
    }

    public static PaymentDocument load(String xmlPath) throws Exception {
        return toPaymentDocument(parse(xmlPath));
    }

    public static PaymentDocument toPaymentDocument(Document dom) {

        PaymentDocument result = new PaymentDocument();
        Element root = dom.getDocumentElement();

        for (Element e : children(child(root, "customers"), "customer")) {
            Customer c = new Customer();
            c.setId(e.getAttribute("id"));
            c.setName(text(e, "name"));
            c.setEmail(text(e, "email"));
            c.setCountry(text(e, "country"));
            result.add(c);
        }

        for (Element e : children(child(root, "merchants"), "merchant")) {
            Merchant m = new Merchant();
            m.setId(e.getAttribute("id"));
            m.setName(text(e, "name"));
            m.setCategory(text(e, "category"));
            m.setCountry(text(e, "country"));
            result.add(m);
        }

        for (Element e : children(child(root, "terminals"), "terminal")) {
            Terminal t = new Terminal();
            t.setId(e.getAttribute("id"));
            t.setMerchantId(text(e, "merchantId"));
            t.setType(text(e, "type"));
            t.setLocation(text(e, "location"));
            t.setStatus(text(e, "status"));
            result.add(t);
        }

        for (Element e : children(child(root, "errorCodes"), "error")) {
            ErrorCode ec = new ErrorCode();
            ec.setCode(e.getAttribute("code"));
            ec.setDescription(text(e, "description"));
            ec.setSeverity(text(e, "severity"));
            result.add(ec);
        }

        for (Element e : children(child(root, "transactions"), "transaction")) {
            Transaction t = new Transaction();
            t.setId(e.getAttribute("id"));
            t.setCustomerId(text(e, "customerId"));
            t.setMerchantId(text(e, "merchantId"));
            t.setChannel(text(e, "channel"));
            t.setPaymentMethod(text(e, "paymentMethod"));
            t.setTransactionType(text(e, "transactionType"));
            t.setTerminalId(text(e, "terminalId"));
            Element amount = child(e, "amount");
            if (amount != null) {
                try {
                    t.setAmount(new BigDecimal(amount.getTextContent().trim()));
                } catch (NumberFormatException ex) {
                    t.setAmount(null);
                }
                t.setCurrency(amount.getAttribute("currency"));
            }
            t.setDate(text(e, "date"));
            t.setStatus(text(e, "status"));
            t.setErrorCode(text(e, "errorCode"));
            result.add(t);
        }

        return result;
    }

    // ----- DOM helpers: only direct children are considered -----

    private static Element child(Element parent, String name) {
        if (parent == null) {
            return null;
        }
        for (Node n = parent.getFirstChild(); n != null; n = n.getNextSibling()) {
            if (n instanceof Element && name.equals(n.getNodeName())) {
                return (Element) n;
            }
        }
        return null;
    }

    private static java.util.List<Element> children(Element parent, String name) {
        java.util.List<Element> list = new java.util.ArrayList<>();
        if (parent != null) {
            NodeList nodes = parent.getChildNodes();
            for (int i = 0; i < nodes.getLength(); i++) {
                Node n = nodes.item(i);
                if (n instanceof Element && name.equals(n.getNodeName())) {
                    list.add((Element) n);
                }
            }
        }
        return list;
    }

    /** Text of a direct child element, or null when the element is absent or empty. */
    private static String text(Element parent, String name) {
        Element e = child(parent, name);
        if (e == null) {
            return null;
        }
        String value = e.getTextContent().trim();
        return value.isEmpty() ? null : value;
    }
}
