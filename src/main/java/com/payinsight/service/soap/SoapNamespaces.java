package com.payinsight.service.soap;

/** Constants shared by the SOAP service, its interface and its clients. */
public final class SoapNamespaces {

    public static final String NAMESPACE = "http://payinsight.com/payment";
    public static final String SERVICE_NAME = "PaymentService";
    public static final String PORT_NAME = "PaymentPort";
    public static final String ADDRESS = "http://localhost:8086/PayInsight/PaymentService";

    private SoapNamespaces() {
    }
}
