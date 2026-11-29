package com.tnbank.mobile.domain.model;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public final class UserSessionTest {
    @Test
    public void parsesRoleAndStatusWithoutUsingDeviceLocale() {
        assertEquals(UserRole.CUSTOMER, UserRole.fromServer("customer"));
        assertEquals(UserRole.OFFICER, UserRole.fromServer("OFFICER"));
        assertEquals(UserRole.GUEST, UserRole.fromServer("invalid"));
        assertEquals(UserStatus.LOCKED, UserStatus.fromServer("locked"));
    }

    @Test
    public void activeSessionRequiresIdentityRoleAndActiveStatus() {
        UserSession active = new UserSession("uid", "user@example.com", UserRole.CUSTOMER, UserStatus.ACTIVE);
        UserSession locked = new UserSession("uid", "user@example.com", UserRole.CUSTOMER, UserStatus.LOCKED);
        assertTrue(active.isAuthenticated());
        assertTrue(active.isActive());
        assertTrue(locked.isAuthenticated());
        assertFalse(locked.isActive());
        assertFalse(UserSession.guest().isAuthenticated());
    }
}
