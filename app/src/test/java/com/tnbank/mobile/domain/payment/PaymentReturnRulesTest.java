package com.tnbank.mobile.domain.payment;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public final class PaymentReturnRulesTest {
    private static final String HOST = "tnbank-api-staging.example.workers.dev";

    @Test public void acceptsOnlyExactHttpsWorkerReturn() {
        assertEquals("util_order-12345678", PaymentReturnRules.trustedOrderId(
                "https://" + HOST + "/v1/payments/vnpay/return?vnp_TxnRef=util_order-12345678"
                        + "&vnp_ResponseCode=00", HOST));
        assertEquals("", PaymentReturnRules.trustedOrderId(
                "http://tnbank-api-staging.example.workers.dev/v1/payments/vnpay/return"
                        + "?vnp_TxnRef=util_order-12345678", HOST));
        assertEquals("", PaymentReturnRules.trustedOrderId(
                "https://evil.example/v1/payments/vnpay/return?vnp_TxnRef=util_order-12345678", HOST));
        assertEquals("", PaymentReturnRules.trustedOrderId(
                "https://" + HOST + "/v1/payments/vnpay/ipn?vnp_TxnRef=util_order-12345678", HOST));
        assertEquals("", PaymentReturnRules.trustedOrderId(
                "tnbank://utilities/order/util_order-12345678", HOST));
    }
}
