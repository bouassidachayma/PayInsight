package com.payinsight.model;

import jakarta.xml.bind.annotation.XmlAccessType;
import jakarta.xml.bind.annotation.XmlAccessorType;
import jakarta.xml.bind.annotation.XmlType;
import java.math.BigDecimal;

/** Monitoring figures for one payment channel. */
@XmlAccessorType(XmlAccessType.FIELD)
@XmlType(name = "ChannelStatistics", propOrder = {
        "channel",
        "transactionCount",
        "approvedCount",
        "declinedCount",
        "pendingCount",
        "approvedAmount"
})
public class ChannelStatistics {

    private String channel;
    private int transactionCount;
    private int approvedCount;
    private int declinedCount;
    private int pendingCount;
    private BigDecimal approvedAmount;  // sum of approved transactions

    public ChannelStatistics() {
    }

    public String getChannel() {
        return channel;
    }

    public void setChannel(String channel) {
        this.channel = channel;
    }

    public int getTransactionCount() {
        return transactionCount;
    }

    public void setTransactionCount(int transactionCount) {
        this.transactionCount = transactionCount;
    }

    public int getApprovedCount() {
        return approvedCount;
    }

    public void setApprovedCount(int approvedCount) {
        this.approvedCount = approvedCount;
    }

    public int getDeclinedCount() {
        return declinedCount;
    }

    public void setDeclinedCount(int declinedCount) {
        this.declinedCount = declinedCount;
    }

    public int getPendingCount() {
        return pendingCount;
    }

    public void setPendingCount(int pendingCount) {
        this.pendingCount = pendingCount;
    }

    public BigDecimal getApprovedAmount() {
        return approvedAmount;
    }

    public void setApprovedAmount(BigDecimal approvedAmount) {
        this.approvedAmount = approvedAmount;
    }
}
