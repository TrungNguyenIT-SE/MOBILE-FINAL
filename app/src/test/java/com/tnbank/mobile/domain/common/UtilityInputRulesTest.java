package com.tnbank.mobile.domain.common;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public final class UtilityInputRulesTest {
    @Test public void normalizesVietnamPhoneWithoutAcceptingInvalidPrefixes() {
        assertEquals("0987654321", UtilityInputRules.normalizePhone("0987 654 321"));
        assertEquals("0987654321", UtilityInputRules.normalizePhone("+84 987 654 321"));
        assertEquals("", UtilityInputRules.normalizePhone("0123456789"));
    }

    @Test public void normalizesDistinctAirportRoute() {
        assertEquals("SGN->HAN", UtilityInputRules.normalizeRoute("sgn → han"));
        assertEquals("", UtilityInputRules.normalizeRoute("SGN-SGN"));
        assertEquals("", UtilityInputRules.normalizeRoute("Saigon-Hanoi"));
    }

    @Test public void validatesBoundedBillReference() {
        assertTrue(UtilityInputRules.isBillReference("PE123456"));
        assertFalse(UtilityInputRules.isBillReference("12"));
        assertFalse(UtilityInputRules.isBillReference("PE 123456"));
    }
}
