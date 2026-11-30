package com.tnbank.mobile.domain.security;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public final class PasswordPolicyTest {
    @Test public void allFourRealtimeCriteriaMustPass() {
        assertEquals(0, PasswordPolicy.score(""));
        assertEquals(1, PasswordPolicy.score("123456789012"));
        assertEquals(2, PasswordPolicy.score("abcdefghij12"));
        assertEquals(3, PasswordPolicy.score("Abcdefghijk1"));
        assertEquals(4, PasswordPolicy.score("Abcdefghij1!"));
        assertTrue(PasswordPolicy.isValid("Abcdefghij1!"));
    }

    @Test public void missingAnyRequiredClassIsRejected() {
        assertFalse(PasswordPolicy.isValid("abcdefghij1!"));
        assertFalse(PasswordPolicy.isValid("ABCDEFGHIJ1!"));
        assertFalse(PasswordPolicy.isValid("Abcdefghijkl"));
        assertFalse(PasswordPolicy.isValid("Abcdefghi1!"));
    }
}
