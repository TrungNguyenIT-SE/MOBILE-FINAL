package com.tnbank.mobile.domain.payment;

import java.net.URI;
import java.net.URLDecoder;
import java.io.UnsupportedEncodingException;

/** Validates the untrusted browser return before routing to a server-authoritative order screen. */
public final class PaymentReturnRules {
    private static final String RETURN_PATH = "/v1/payments/vnpay/return";

    private PaymentReturnRules() { }

    public static String trustedOrderId(String incomingUrl, String expectedHost) {
        if (incomingUrl == null || expectedHost == null || expectedHost.trim().isEmpty()) return "";
        try {
            URI incoming = URI.create(incomingUrl);
            if (!"https".equalsIgnoreCase(incoming.getScheme())
                    || !expectedHost.trim().equalsIgnoreCase(incoming.getHost())
                    || !RETURN_PATH.equals(incoming.getPath())) return "";
            String orderId = queryValue(incoming.getRawQuery(), "vnp_TxnRef");
            return orderId.matches("[A-Za-z0-9_-]{8,100}") ? orderId : "";
        } catch (IllegalArgumentException error) {
            return "";
        }
    }

    private static String queryValue(String rawQuery, String key) {
        if (rawQuery == null) return "";
        for (String pair : rawQuery.split("&")) {
            int separator = pair.indexOf('=');
            String rawKey = separator < 0 ? pair : pair.substring(0, separator);
            if (key.equals(decode(rawKey))) {
                String value = separator < 0 ? "" : pair.substring(separator + 1);
                return decode(value);
            }
        }
        return "";
    }

    private static String decode(String value) {
        try {
            return URLDecoder.decode(value, "UTF-8");
        } catch (UnsupportedEncodingException impossible) {
            throw new IllegalStateException(impossible);
        }
    }
}
