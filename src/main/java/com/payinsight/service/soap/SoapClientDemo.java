package com.payinsight.service.soap;

import com.payinsight.model.ChannelStatistics;
import com.payinsight.model.Transaction;
import com.payinsight.model.ValidationResult;

import jakarta.xml.ws.BindingProvider;
import jakarta.xml.ws.Service;

import javax.xml.namespace.QName;
import java.math.BigDecimal;

/**
 * Console SOAP client (lifecycle step "consumption"): builds a proxy from the WSDL and calls the service.
 * Start {@link PayInsightServer} first. The WSDL address can be given as the first argument; the credentials
 * come from the environment variables SOAP_USER and SOAP_PASSWORD (never on the command line).
 */
public class SoapClientDemo {

    public static void main(String[] args) throws Exception {

        String wsdl = (args.length > 0 ? args[0] : SoapNamespaces.ADDRESS + "?wsdl");

        Service service = Service.create(java.net.URI.create(wsdl).toURL(), new QName(SoapNamespaces.NAMESPACE, SoapNamespaces.SERVICE_NAME));
        // The proxy: a local object whose methods send SOAP requests over HTTP.
        IPaymentService proxy = service.getPort(new QName(SoapNamespaces.NAMESPACE, SoapNamespaces.PORT_NAME), IPaymentService.class);

        // The service needs credentials: set SOAP_USER / SOAP_PASSWORD (an AGENT or ADMIN account, see AccountTool).
        String user = System.getenv("SOAP_USER");
        String password = System.getenv("SOAP_PASSWORD");
        if (user != null && password != null) {
            ((BindingProvider) proxy).getRequestContext().put(BindingProvider.USERNAME_PROPERTY, user);
            ((BindingProvider) proxy).getRequestContext().put(BindingProvider.PASSWORD_PROPERTY, password);
        } else {
            System.out.println("(no SOAP_USER / SOAP_PASSWORD: the first call will be refused with an UNAUTHORIZED fault)");
        }

        System.out.println("--- getTransaction(TX001)");
        Transaction t = proxy.getTransaction("TX001");
        System.out.println(t.getId() + " " + t.getChannel() + " " + t.getAmount() + " " + t.getCurrency() + " " + t.getStatus());

        System.out.println("--- getTransactionCount()");
        System.out.println(proxy.getTransactionCount());

        System.out.println("--- getChannelStatistics()");
        for (ChannelStatistics s : proxy.getChannelStatistics()) {
            System.out.println(s.getChannel() + ": " + s.getTransactionCount() + " transactions, approved amount " + s.getApprovedAmount());
        }

        System.out.println("--- getTransactionsAboveAmount(500)");
        for (Transaction x : proxy.getTransactionsAboveAmount(new BigDecimal("500"))) {
            System.out.println(x.getId() + " " + x.getAmount());
        }

        System.out.println("--- validateTransaction(ATM without terminal)");
        Transaction bad = new Transaction();
        bad.setId("TX900");
        bad.setCustomerId("C001");
        bad.setMerchantId("M001");
        bad.setChannel("ATM");
        bad.setPaymentMethod("BANK_CARD");
        bad.setTransactionType("WITHDRAWAL");
        bad.setAmount(new BigDecimal("50.00"));
        bad.setCurrency("TND");
        bad.setDate("2026-12-01");
        bad.setStatus("approved");
        ValidationResult result = proxy.validateTransaction(bad);
        System.out.println("valid = " + result.isValid() + " " + result.getErrors());

        System.out.println("--- getTransaction(TX999)  -> SOAP Fault expected");
        try {
            proxy.getTransaction("TX999");
        } catch (PaymentFault fault) {
            System.out.println("SOAP Fault: " + fault.getMessage() + " [" + fault.getFaultInfo().getCode() + "]");
        }
    }
}
