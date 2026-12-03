package com.payinsight.business;

import java.math.BigDecimal;

/**
 * Stands in for the external payment provider of a wallet payment. PayInsight itself never authorizes or moves money:
 * in a real deployment the provider's answer would arrive from the provider. The decision is taken on the SERVER,
 * never by the client, so that a customer cannot choose the outcome of his own payment.
 *
 * Demo rule: up to 500 TND the payment is approved, above that it is declined (error 51, insufficient funds).
 * With the setting demo.provider=false every customer payment stays "pending" until an administrator updates it.
 */
public final class PaymentProviderSimulator {

    public static final BigDecimal APPROVAL_LIMIT = new BigDecimal("500");

    private PaymentProviderSimulator() {
    }

    public static final class Decision {
        public final String status;
        public final String errorCode;

        Decision(String status, String errorCode) {
            this.status = status;
            this.errorCode = errorCode;
        }
    }

    public static Decision decide(BigDecimal amount, boolean providerEnabled) {
        if (!providerEnabled || amount == null) {
            return new Decision("pending", null);
        }
        return amount.compareTo(APPROVAL_LIMIT) <= 0 ? new Decision("approved", null) : new Decision("declined", "51");
    }
}
