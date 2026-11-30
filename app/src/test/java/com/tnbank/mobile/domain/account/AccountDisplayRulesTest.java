package com.tnbank.mobile.domain.account;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public final class AccountDisplayRulesTest {
    @Test
    public void monthlyProfitUsesBasisPointsAndRoundsDown() {
        assertEquals(600_000L, AccountDisplayRules.monthlySavingsProfit(120_000_000L, 600));
        assertEquals(0L, AccountDisplayRules.monthlySavingsProfit(1L, 1));
    }

    @Test
    public void mortgageFrequencyMapsToExpectedPaymentsPerYear() {
        assertEquals(12, AccountDisplayRules.paymentsPerYear("MONTHLY"));
        assertEquals(26, AccountDisplayRules.paymentsPerYear("BIWEEKLY"));
        assertThrows(IllegalArgumentException.class,
                () -> AccountDisplayRules.paymentsPerYear("WEEKLY"));
    }

    @Test
    public void timestampUsesVietnamTimezone() {
        assertEquals("29/11/2026 06:00",
                AccountDisplayRules.formatTimestamp("2026-11-28T23:00:00Z"));
    }

    @Test
    public void vndFormattingUsesGroupingAndNoDecimalFraction() {
        String formatted = AccountDisplayRules.formatVnd(1_234_567L);
        assertTrue(formatted.contains("1.234.567"));
        assertTrue(formatted.contains("₫"));
    }

    @Test
    public void accountNumberMaskNeverExposesMoreThanLastFourCharacters() {
        assertEquals("•••• 5678", AccountDisplayRules.maskAccountNumber("12345678"));
        assertEquals("•••• 123", AccountDisplayRules.maskAccountNumber("123"));
        assertEquals("••••", AccountDisplayRules.maskAccountNumber(""));
        assertEquals("••••", AccountDisplayRules.maskAccountNumber(null));
    }

    @Test
    public void accountTypesAndStatusesUseFriendlyVietnameseLabels() {
        assertEquals("Tài khoản thanh toán", AccountDisplayRules.typeLabel("CHECKING"));
        assertEquals("Tài khoản tiết kiệm", AccountDisplayRules.typeLabel("SAVING"));
        assertEquals("Khoản vay thế chấp", AccountDisplayRules.typeLabel("MORTGAGE"));
        assertEquals("Đang hoạt động", AccountDisplayRules.statusLabel("ACTIVE"));
        assertEquals("Hằng tháng", AccountDisplayRules.paymentFrequencyLabel("MONTHLY"));
        assertEquals("Mỗi hai tuần", AccountDisplayRules.paymentFrequencyLabel("BIWEEKLY"));
        assertEquals("Nạp tiền", AccountDisplayRules.transactionTypeLabel("DEPOSIT"));
        assertEquals("Thành công", AccountDisplayRules.transactionStatusLabel("COMPLETED"));
    }
}
