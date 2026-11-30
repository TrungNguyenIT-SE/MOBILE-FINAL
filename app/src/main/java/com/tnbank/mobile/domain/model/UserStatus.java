package com.tnbank.mobile.domain.model;

import java.util.Locale;

public enum UserStatus {
    ACTIVE,
    DISABLED,
    LOCKED,
    DELETED,
    UNKNOWN;

    public static UserStatus fromServer(String value) {
        if (value == null) return UNKNOWN;
        try {
            return UserStatus.valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ignored) {
            return UNKNOWN;
        }
    }
}
