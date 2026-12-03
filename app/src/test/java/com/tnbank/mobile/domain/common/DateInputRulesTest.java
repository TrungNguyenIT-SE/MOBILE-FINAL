package com.tnbank.mobile.domain.common;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import org.junit.Test;

import java.time.LocalDate;

public final class DateInputRulesTest {
    @Test
    public void convertsDisplayAndBackendDatesStrictly() {
        assertEquals("2026-12-03", DateInputRules.toBackend("03/12/2026"));
        assertEquals("03/12/2026", DateInputRules.toDisplay("2026-12-03"));
        assertEquals("09/01/2027", DateInputRules.formatDisplay(LocalDate.of(2027, 1, 9)));
    }

    @Test
    public void rejectsImpossibleOrAmbiguousDates() {
        assertThrows(IllegalArgumentException.class,
                () -> DateInputRules.toBackend("31/02/2026"));
        assertThrows(IllegalArgumentException.class,
                () -> DateInputRules.toBackend("03-12-2026"));
    }
}
