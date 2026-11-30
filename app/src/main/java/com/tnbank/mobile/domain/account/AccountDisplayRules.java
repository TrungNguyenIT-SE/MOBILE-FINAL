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

    public static String typeLabel(String type) {
        if ("CHECKING".equals(type)) return "Tài khoản thanh toán";
        if ("SAVING".equals(type)) return "Tài khoản tiết kiệm";
        if ("MORTGAGE".equals(type)) return "Khoản vay thế chấp";
        return "Tài khoản ngân hàng";
    }

    public static String statusLabel(String status) {
        if ("ACTIVE".equals(status)) return "Đang hoạt động";
        if ("LOCKED".equals(status)) return "Tạm khóa";
        if ("DISABLED".equals(status)) return "Ngừng hoạt động";
        if ("CLOSED".equals(status)) return "Đã đóng";
        return "Chưa xác định";
    }

    public static String paymentFrequencyLabel(String frequency) {
        if ("MONTHLY".equals(frequency)) return "Hằng tháng";
        if ("BIWEEKLY".equals(frequency)) return "Mỗi hai tuần";
        return "Theo lịch hợp đồng";
    }

    public static String transactionTypeLabel(String type) {
        if ("DEPOSIT".equals(type)) return "Nạp tiền";
        if ("WITHDRAW".equals(type)) return "Rút tiền";
        if ("TRANSFER".equals(type) || "INTERNAL_TRANSFER".equals(type)) return "Chuyển khoản nội bộ";
        if ("INTERBANK_TRANSFER".equals(type)) return "Chuyển khoản liên ngân hàng";
        if ("UTILITY_PAYMENT".equals(type)) return "Thanh toán dịch vụ";
        if ("PAYMENT".equals(type)) return "Thanh toán";
        if ("REVERSAL".equals(type)) return "Hoàn tiền";
        return type == null || type.isEmpty() ? "Giao dịch" : type;
    }

    public static String transactionStatusLabel(String status) {
        if ("COMPLETED".equals(status)) return "Thành công";
        if ("PENDING".equals(status)) return "Đang xử lý";
        if ("FAILED".equals(status)) return "Thất bại";
        if ("REVERSED".equals(status)) return "Đã hoàn tiền";
        return status == null || status.isEmpty() ? "Chưa xác định" : status;
    }
}
