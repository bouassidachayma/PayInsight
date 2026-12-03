package com.payinsight.model;

import jakarta.xml.bind.annotation.XmlAccessType;
import jakarta.xml.bind.annotation.XmlAccessorType;
import jakarta.xml.bind.annotation.XmlType;
import java.math.BigDecimal;

/** A payment transaction recorded by PayInsight (it is never executed by PayInsight). */
@XmlAccessorType(XmlAccessType.FIELD)
@XmlType(name = "Transaction", propOrder = {
        "id",
        "customerId",
        "merchantId",
        "channel",
        "paymentMethod",
        "transactionType",
        "terminalId",
        "amount",
        "currency",
        "date",
        "status",
        "errorCode"
})
public class Transaction {

    private String id;  // TX001
    private String customerId;
    private String merchantId;
    private String channel;  // ONLINE, MOBILE, ATM or POS
    private String paymentMethod;  // BANK_CARD, DIGITAL_WALLET or BANK_TRANSFER
    private String transactionType;  // PURCHASE, WITHDRAWAL or TRANSFER
    private String terminalId;  // required for ATM and POS only
    private BigDecimal amount;  // exact decimal, never double
    private String currency;  // TND
    private String date;  // ISO date yyyy-MM-dd
    private String status;  // approved, declined or pending
    private String errorCode;  // required when declined

    public Transaction() {
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getCustomerId() {
        return customerId;
    }

    public void setCustomerId(String customerId) {
        this.customerId = customerId;
    }

    public String getMerchantId() {
        return merchantId;
    }

    public void setMerchantId(String merchantId) {
        this.merchantId = merchantId;
    }

    public String getChannel() {
        return channel;
    }

    public void setChannel(String channel) {
        this.channel = channel;
    }

    public String getPaymentMethod() {
        return paymentMethod;
    }

    public void setPaymentMethod(String paymentMethod) {
        this.paymentMethod = paymentMethod;
    }

    public String getTransactionType() {
        return transactionType;
    }

    public void setTransactionType(String transactionType) {
        this.transactionType = transactionType;
    }

    public String getTerminalId() {
        return terminalId;
    }

    public void setTerminalId(String terminalId) {
        this.terminalId = terminalId;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public void setAmount(BigDecimal amount) {
        this.amount = amount;
    }

    public String getCurrency() {
        return currency;
    }

    public void setCurrency(String currency) {
        this.currency = currency;
    }

    public String getDate() {
        return date;
    }

    public void setDate(String date) {
        this.date = date;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getErrorCode() {
        return errorCode;
    }

    public void setErrorCode(String errorCode) {
        this.errorCode = errorCode;
    }
}
