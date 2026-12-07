package com.restaurant.pos.validation;

public final class CsvSanitizer {
    private CsvSanitizer() {}

    public static String sanitize(Object value) {
        if (value == null) {
            return "";
        }
        String str = value.toString();
        if (str.isEmpty()) {
            return str;
        }
        char firstRaw = str.charAt(0);
        if (firstRaw == '\t' || firstRaw == '\r' || firstRaw == '\n') {
            return "'" + str;
        }
        String trimmed = str.trim();
        if (!trimmed.isEmpty()) {
            char firstTrimmed = trimmed.charAt(0);
            if (firstTrimmed == '=' || firstTrimmed == '+' || firstTrimmed == '-' || firstTrimmed == '@') {
                return "'" + str;
            }
        }
        return str;
    }

    public static Object[] sanitizeArray(Object... values) {
        Object[] sanitized = new Object[values.length];
        for (int i = 0; i < values.length; i++) {
            sanitized[i] = sanitize(values[i]);
        }
        return sanitized;
    }
}
