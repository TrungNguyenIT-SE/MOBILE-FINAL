package com.tnbank.mobile.domain.model;

import java.util.Locale;

public enum UserRole {
    GUEST,
    CUSTOMER,
    OFFICER;

    public static UserRole fromServer(String value) {
        if (value == null) return GUEST;
        try {
            return UserRole.valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ignored) {
            return GUEST;
        }
    }
}
