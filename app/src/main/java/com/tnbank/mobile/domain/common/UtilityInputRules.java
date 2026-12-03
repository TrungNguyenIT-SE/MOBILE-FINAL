package com.tnbank.mobile.domain.common;

import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Pure client-side checks before requesting a quote; the Worker remains authoritative. */
public final class UtilityInputRules {
    private static final Pattern VIETNAM_PHONE = Pattern.compile("^(?:\\+84|0)(?:3|5|7|8|9)\\d{8}$");
    private static final Pattern AIRPORT_ROUTE = Pattern.compile(
            "^\\s*([A-Za-z]{3})\\s*(?:->|→|-)\\s*([A-Za-z]{3})\\s*$");
    private static final Pattern BILL_REFERENCE = Pattern.compile("^[A-Za-z0-9][A-Za-z0-9._/-]{4,39}$");

    private UtilityInputRules() { }

    public static String normalizePhone(String input) {
        String value = input == null ? "" : input.replaceAll("[\\s.()-]", "");
        if (!VIETNAM_PHONE.matcher(value).matches()) return "";
        return value.startsWith("+84") ? "0" + value.substring(3) : value;
    }

    public static String normalizeRoute(String input) {
        String value = input == null ? "" : Normalizer.normalize(input, Normalizer.Form.NFKC);
        Matcher matcher = AIRPORT_ROUTE.matcher(value);
        if (!matcher.matches()) return "";
        String origin = matcher.group(1).toUpperCase(Locale.ROOT);
        String destination = matcher.group(2).toUpperCase(Locale.ROOT);
        return origin.equals(destination) ? "" : origin + "->" + destination;
    }

    public static boolean isBillReference(String input) {
        return input != null && BILL_REFERENCE.matcher(input.trim()).matches();
    }
}
