package com.tnbank.mobile.domain.common;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;

/** Shared strict conversion for all calendar-backed date fields. */
public final class DateInputRules {
    private static final DateTimeFormatter DISPLAY = DateTimeFormatter
            .ofPattern("dd/MM/uuuu")
            .withResolverStyle(ResolverStyle.STRICT);

    private DateInputRules() {
    }

    public static LocalDate parse(String value) {
        String normalized = value == null ? "" : value.trim();
        try {
            return LocalDate.parse(normalized, DISPLAY);
        } catch (DateTimeParseException displayError) {
            try {
                return LocalDate.parse(normalized, DateTimeFormatter.ISO_LOCAL_DATE);
            } catch (DateTimeParseException isoError) {
                throw new IllegalArgumentException("Invalid date", displayError);
            }
        }
    }

    public static String toBackend(String value) {
        return parse(value).format(DateTimeFormatter.ISO_LOCAL_DATE);
    }

    public static String toDisplay(String value) {
        if (value == null || value.trim().isEmpty()) return "";
        return parse(value).format(DISPLAY);
    }

    public static String formatDisplay(LocalDate value) {
        return value.format(DISPLAY);
    }
}
