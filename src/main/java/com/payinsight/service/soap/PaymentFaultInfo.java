package com.payinsight.service.soap;

import jakarta.xml.bind.annotation.XmlAccessType;
import jakarta.xml.bind.annotation.XmlAccessorType;
import jakarta.xml.bind.annotation.XmlType;

import java.util.ArrayList;
import java.util.List;

/** Detail carried by a SOAP Fault: a machine-readable code and the list of problems. */
@XmlAccessorType(XmlAccessType.FIELD)
@XmlType(name = "PaymentFaultInfo", propOrder = {"code", "details"})
public class PaymentFaultInfo {

    /** VALIDATION_FAILED, NOT_FOUND, CONFLICT or INTERNAL_ERROR. */
    private String code;
    private List<String> details = new ArrayList<>();

    public PaymentFaultInfo() {
    }

    public PaymentFaultInfo(String code, List<String> details) {
        this.code = code;
        this.details = new ArrayList<>(details);
    }

    public String getCode() {
        return code;
    }

    public void setCode(String code) {
        this.code = code;
    }

    public List<String> getDetails() {
        return details;
    }

    public void setDetails(List<String> details) {
        this.details = details;
    }
}
