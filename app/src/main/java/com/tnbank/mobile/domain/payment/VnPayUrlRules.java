package com.tnbank.mobile.domain.payment;

import java.net.URI;

/** Fail-closed allowlist for the external VNPay Sandbox browser hand-off. */
public final class VnPayUrlRules {
    private static final String SANDBOX_HOST = "sandbox.vnpayment.vn";
    private static final String PAYMENT_PATH = "/paymentv2/vpcpay.html";

    private VnPayUrlRules() { }

    public static boolean isTrustedPaymentUrl(String rawUrl) {
        if (rawUrl == null || rawUrl.trim().isEmpty()) return false;
        try {
            URI uri = URI.create(rawUrl);
            return "https".equalsIgnoreCase(uri.getScheme())
                    && SANDBOX_HOST.equalsIgnoreCase(uri.getHost())
                    && PAYMENT_PATH.equals(uri.getPath())
                    && uri.getRawUserInfo() == null
                    && uri.getPort() == -1
                    && uri.getRawFragment() == null;
        } catch (IllegalArgumentException error) {
            return false;
        }
    }
}
