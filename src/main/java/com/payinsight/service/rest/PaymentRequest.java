package com.payinsight.service.rest;

import java.math.BigDecimal;

/** Body of POST /api/me/payments: the customer chooses ONLY the merchant and the amount. Everything else is set by the server. */
public class PaymentRequest {

    private String merchantId;
    private BigDecimal amount;

    public PaymentRequest() {
    }

    public String getMerchantId() { return merchantId; }
    public void setMerchantId(String merchantId) { this.merchantId = merchantId; }

    public BigDecimal getAmount() { return amount; }
    public void setAmount(BigDecimal amount) { this.amount = amount; }
}
