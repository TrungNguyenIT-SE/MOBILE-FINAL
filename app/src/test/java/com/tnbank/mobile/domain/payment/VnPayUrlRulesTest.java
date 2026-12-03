package com.tnbank.mobile.domain.payment;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public final class VnPayUrlRulesTest {
    @Test public void acceptsOnlyExactSandboxPaymentEndpoint() {
        assertTrue(VnPayUrlRules.isTrustedPaymentUrl(
                "https://sandbox.vnpayment.vn/paymentv2/vpcpay.html?vnp_TxnRef=order_12345678"));
        assertFalse(VnPayUrlRules.isTrustedPaymentUrl(
                "http://sandbox.vnpayment.vn/paymentv2/vpcpay.html?vnp_TxnRef=order_12345678"));
        assertFalse(VnPayUrlRules.isTrustedPaymentUrl(
                "https://sandbox.vnpayment.vn.evil.example/paymentv2/vpcpay.html"));
        assertFalse(VnPayUrlRules.isTrustedPaymentUrl(
                "https://sandbox.vnpayment.vn/merchant_webapi/api/transaction"));
        assertFalse(VnPayUrlRules.isTrustedPaymentUrl(
                "https://user@sandbox.vnpayment.vn/paymentv2/vpcpay.html"));
        assertFalse(VnPayUrlRules.isTrustedPaymentUrl(null));
    }
}
