package com.tnbank.mobile.ui.officer;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import com.tnbank.mobile.domain.customer.CustomerInputRules;

import org.junit.Test;

public final class CustomerInputRulesTest {
    @Test
    public void displayDateConvertsToBackendIsoDate() {
        assertEquals("2006-02-20", CustomerInputRules.toBackendDate("20/02/2006"));
        assertEquals("20/02/2006", CustomerInputRules.toDisplayDate("2006-02-20"));
    }

    @Test
    public void invalidCalendarDateIsRejected() {
        assertThrows(IllegalArgumentException.class,
                () -> CustomerInputRules.toBackendDate("31/02/2006"));
    }

    @Test
    public void localVietnamPhoneIsNormalizedToE164() {
        String normalized = CustomerInputRules.normalizeVietnamPhone("0367 235 255");
        assertEquals("+84367235255", normalized);
        assertTrue(CustomerInputRules.isE164Phone(normalized));
        assertFalse(CustomerInputRules.isE164Phone("0367235255"));
    }
}
