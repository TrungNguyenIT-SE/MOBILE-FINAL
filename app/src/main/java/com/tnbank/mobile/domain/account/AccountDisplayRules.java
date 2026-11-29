package com.tnbank.mobile.domain.account;

import java.math.BigInteger;
import java.text.NumberFormat;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Locale;

public final class AccountDisplayRules {
    private static final Locale VIETNAMESE = Locale.forLanguageTag("vi-VN");
    private static final ZoneId VIETNAM = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter
            .ofPattern("dd/MM/yyyy HH:mm", VIETNAMESE).withZone(VIETNAM);

    private AccountDisplayRules() { }

    public static String formatVnd(long amountMinor) {
        NumberFormat formatter = NumberFormat.getCurrencyInstance(VIETNAMESE);
        formatter.setMaximumFractionDigits(0);
        formatter.setMinimumFractionDigits(0);
        return formatter.format(amountMinor);
    }

    public static String formatTimestamp(String timestamp) {
        if (timestamp == null || timestamp.isEmpty()) return "—";
        try {
            return DATE_TIME.format(Instant.parse(timestamp));
        } catch (DateTimeParseException ignored) {
            return timestamp;
        }
    }

    public static String maskAccountNumber(String accountNumber) {
        if (accountNumber == null || accountNumber.isEmpty()) return "••••";
        int visibleFrom = Math.max(0, accountNumber.length() - 4);
        return "•••• " + accountNumber.substring(visibleFrom);
    }

    public static long monthlySavingsProfit(long balanceMinor, int annualInterestBps) {
        if (balanceMinor < 0 || annualInterestBps < 0) throw new IllegalArgumentException("negative value");
        BigInteger result = BigInteger.valueOf(balanceMinor).multiply(BigInteger.valueOf(annualInterestBps))
                .divide(BigInteger.valueOf(120_000L));
        if (result.compareTo(BigInteger.valueOf(Long.MAX_VALUE)) > 0) {
            throw new ArithmeticException("monthly profit exceeds long range");
        }
        return result.longValue();
    }

    public static int paymentsPerYear(String frequency) {
        if ("MONTHLY".equals(frequency)) return 12;
        if ("BIWEEKLY".equals(frequency)) return 26;
        throw new IllegalArgumentException("Unsupported frequency");
    }
}
