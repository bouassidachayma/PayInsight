package com.payinsight.model;

import jakarta.xml.bind.annotation.XmlAccessType;
import jakarta.xml.bind.annotation.XmlAccessorType;
import jakarta.xml.bind.annotation.XmlType;

/** A payment error code with its severity. */
@XmlAccessorType(XmlAccessType.FIELD)
@XmlType(name = "ErrorCode", propOrder = {
        "code",
        "description",
        "severity"
})
public class ErrorCode {

    private String code;  // two digits, e.g. 51
    private String description;
    private String severity;  // low, medium or high

    public ErrorCode() {
    }

    public String getCode() {
        return code;
    }

    public void setCode(String code) {
        this.code = code;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getSeverity() {
        return severity;
    }

    public void setSeverity(String severity) {
        this.severity = severity;
    }
}
