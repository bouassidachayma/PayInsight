package com.payinsight.service.soap;

import jakarta.xml.ws.WebFault;

/**
 * Business error reported to SOAP clients as a SOAP Fault.
 * The client receives the message (faultstring) and a {@link PaymentFaultInfo} (detail element).
 */
@WebFault(name = "PaymentFault", targetNamespace = SoapNamespaces.NAMESPACE)
public class PaymentFault extends Exception {

    private final PaymentFaultInfo faultInfo;

    public PaymentFault(String message, PaymentFaultInfo faultInfo) {
        super(message);
        this.faultInfo = faultInfo;
    }

    public PaymentFault(String message, PaymentFaultInfo faultInfo, Throwable cause) {
        super(message, cause);
        this.faultInfo = faultInfo;
    }

    public PaymentFaultInfo getFaultInfo() {
        return faultInfo;
    }
}
