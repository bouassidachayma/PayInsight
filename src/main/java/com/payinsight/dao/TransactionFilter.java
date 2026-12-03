package com.payinsight.dao;

import java.math.BigDecimal;

/** Optional criteria for listing transactions. A null field means "no filter". */
public class TransactionFilter {

    private String channel;
    private String status;
    private String customerId;
    private String merchantId;
    private BigDecimal minAmount;

    public String getChannel() { return channel; }
    public TransactionFilter channel(String channel) { this.channel = channel; return this; }

    public String getStatus() { return status; }
    public TransactionFilter status(String status) { this.status = status; return this; }

    public String getCustomerId() { return customerId; }
    public TransactionFilter customerId(String customerId) { this.customerId = customerId; return this; }

    public String getMerchantId() { return merchantId; }
    public TransactionFilter merchantId(String merchantId) { this.merchantId = merchantId; return this; }

    public BigDecimal getMinAmount() { return minAmount; }
    public TransactionFilter minAmount(BigDecimal minAmount) { this.minAmount = minAmount; return this; }
}
