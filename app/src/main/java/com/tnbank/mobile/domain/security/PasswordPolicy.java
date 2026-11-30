package com.tnbank.mobile.domain.security;

public final class PasswordPolicy {
    private PasswordPolicy() { }

    public static boolean hasMinimumLength(String value) { return value != null && value.length() >= 12; }
    public static boolean hasLowercase(String value) { return value != null && value.matches(".*[a-z].*"); }
    public static boolean hasUppercase(String value) { return value != null && value.matches(".*[A-Z].*"); }
    public static boolean hasNumberAndSpecial(String value) {
        return value != null && value.matches(".*\\d.*") && value.matches(".*[^A-Za-z0-9].*");
    }
    public static int score(String value) {
        int score = 0;
        if (hasMinimumLength(value)) score++;
        if (hasLowercase(value)) score++;
        if (hasUppercase(value)) score++;
        if (hasNumberAndSpecial(value)) score++;
        return score;
    }
    public static boolean isValid(String value) { return score(value) == 4 && value.length() <= 128; }
}
