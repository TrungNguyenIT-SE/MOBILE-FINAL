package com.tnbank.mobile.domain.customer;

import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;

public final class CustomerInputRules {
    private static final DateTimeFormatter DISPLAY_DATE = DateTimeFormatter
            .ofPattern("dd/MM/uuuu")
            .withResolverStyle(ResolverStyle.STRICT);
    private static final LocalDate MINIMUM_BIRTH_DATE = LocalDate.of(1900, 1, 1);

    private CustomerInputRules() {
    }

    public static LocalDate parseBirthDate(String value) {
        String normalized = value == null ? "" : value.trim();
        LocalDate date;
        try {
            date = LocalDate.parse(normalized, DISPLAY_DATE);
        } catch (DateTimeParseException displayError) {
            try {
                date = LocalDate.parse(normalized, DateTimeFormatter.ISO_LOCAL_DATE);
            } catch (DateTimeParseException isoError) {
                throw new IllegalArgumentException("Invalid birth date", displayError);
            }
        }
        if (date.isBefore(MINIMUM_BIRTH_DATE) || date.isAfter(LocalDate.now())) {
            throw new IllegalArgumentException("Birth date is outside the supported range");
        }
        return date;
    }

    public static String toBackendDate(String value) {
        return parseBirthDate(value).format(DateTimeFormatter.ISO_LOCAL_DATE);
    }

    public static String toDisplayDate(String value) {
        try {
            return parseBirthDate(value).format(DISPLAY_DATE);
        } catch (IllegalArgumentException | DateTimeException error) {
            return value == null ? "" : value;
        }
    }

    public static String formatDisplayDate(LocalDate date) {
        return date.format(DISPLAY_DATE);
    }

    public static String normalizeVietnamPhone(String value) {
        String phone = value == null ? "" : value.trim()
                .replace(" ", "")
                .replace("-", "")
                .replace(".", "")
                .replace("(", "")
                .replace(")", "");
        if (phone.matches("^0[0-9]{9}$")) {
            return "+84" + phone.substring(1);
        }
        if (phone.matches("^84[0-9]{9}$")) {
            return "+" + phone;
        }
        return phone;
    }

    public static boolean isE164Phone(String value) {
        return value != null && value.matches("^[+][1-9][0-9]{7,14}$");
    }
}
