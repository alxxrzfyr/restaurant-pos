package com.restaurant.pos.validation;

import com.restaurant.pos.exception.ValidationException;
import com.restaurant.pos.model.Money;

import java.math.BigDecimal;
import java.util.regex.Pattern;

public final class Validator {

    public static final BigDecimal MAX_MONEY = new BigDecimal("9999999.99");
    public static final BigDecimal MAX_VAT_PERCENT = new BigDecimal("100.00");

    private static final Pattern NAME_PATTERN = Pattern.compile("^[\\p{L}0-9 \\-.,&()']+$");
    private static final Pattern UNICODE_LETTER_PATTERN = Pattern.compile("\\p{L}");
    private static final Pattern USERNAME_PATTERN = Pattern.compile("^[a-zA-Z0-9](?:[a-zA-Z0-9_.-]{1,48}[a-zA-Z0-9])$");
    private static final Pattern ASCII_LETTER_PATTERN = Pattern.compile("[a-zA-Z]");
    private static final Pattern TABLE_NUMBER_PATTERN = Pattern.compile("^[a-zA-Z0-9][a-zA-Z0-9 #\\-]{0,15}$");
    private static final Pattern PHONE_PATTERN = Pattern.compile("^[0-9+\\-() ]+$");
    private static final Pattern MONEY_PATTERN = Pattern.compile("^\\d+(\\.\\d{1,2})?$");
    private static final Pattern VAT_PATTERN = Pattern.compile("^\\d{1,3}(\\.\\d{1,2})?$");

    private Validator() {}

    public static void requireNonEmpty(String value, String fieldName) {
        if (value == null || value.trim().isEmpty() || hasControlChars(value)) {
            throw new ValidationException(fieldName + " cannot be empty or contain control characters.");
        }
    }

    public static String requireValidName(String value, String fieldName) {
        requireNonEmpty(value, fieldName);
        String trimmed = value.trim();
        if (trimmed.length() > 100) {
            throw new ValidationException(fieldName + " is too long (max 100 chars).");
        }
        if (!NAME_PATTERN.matcher(trimmed).matches() || !UNICODE_LETTER_PATTERN.matcher(trimmed).find()) {
            throw new ValidationException(fieldName + " contains invalid characters or lacks letters.");
        }
        return trimmed;
    }

    public static String requireValidUsername(String value) {
        if (value == null || value.trim().isEmpty() || hasControlChars(value)) {
            throw new ValidationException(
                    "Username must be 3 to 50 characters using letters, numbers, dots, hyphens, or underscores.");
        }
        String trimmed = value.trim();
        if (!USERNAME_PATTERN.matcher(trimmed).matches() || !ASCII_LETTER_PATTERN.matcher(trimmed).find()) {
            throw new ValidationException(
                    "Username must be 3 to 50 characters using letters, numbers, dots, hyphens, or underscores, and include a letter.");
        }
        return trimmed;
    }

    public static void requireValidPassword(char[] password) {
        if (password == null || password.length < 6 || password.length > 128) {
            throw new ValidationException("Password must be between 6 and 128 characters.");
        }
        boolean hasNonWhitespace = false;
        for (char c : password) {
            if (Character.isISOControl(c)) {
                throw new ValidationException("Password cannot contain control characters.");
            }
            if (!Character.isWhitespace(c)) {
                hasNonWhitespace = true;
            }
        }
        if (!hasNonWhitespace) {
            throw new ValidationException("Password cannot be blank.");
        }
    }

    public static String requireValidReason(String value, String fieldName) {
        requireNonEmpty(value, fieldName);
        String trimmed = value.trim();
        if (trimmed.length() < 3 || trimmed.length() > 200) {
            throw new ValidationException(fieldName + " must be between 3 and 200 characters.");
        }
        if (!UNICODE_LETTER_PATTERN.matcher(trimmed).find()) {
            throw new ValidationException(fieldName + " must contain at least one letter.");
        }
        return trimmed;
    }

    public static String requireOptionalText(String value, String fieldName, int maxLength) {
        if (value == null || value.isBlank()) {
            return "";
        }
        if (hasControlChars(value)) {
            throw new ValidationException(fieldName + " cannot contain control characters.");
        }
        String trimmed = value.trim();
        if (trimmed.length() > maxLength) {
            throw new ValidationException(fieldName + " is too long (max " + maxLength + " chars).");
        }
        return trimmed;
    }

    public static String requireOptionalTableNumber(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        if (hasControlChars(value)) {
            throw new ValidationException("Table number cannot contain control characters.");
        }
        String trimmed = value.trim();
        if (trimmed.length() > 16 || !TABLE_NUMBER_PATTERN.matcher(trimmed).matches()) {
            throw new ValidationException("Table number must be 1 to 16 alphanumeric characters, spaces, #, or hyphens.");
        }
        return trimmed;
    }

    public static String requireOptionalPhone(String value) {
        if (value == null || value.isBlank()) {
            return "";
        }
        if (hasControlChars(value)) {
            throw new ValidationException("Phone number cannot contain control characters.");
        }
        String trimmed = value.trim();
        if (trimmed.length() > 30 || !PHONE_PATTERN.matcher(trimmed).matches() || countDigits(trimmed) < 7) {
            throw new ValidationException("Phone number must contain at least 7 digits and valid phone characters.");
        }
        return trimmed;
    }

    public static Money parseMoney(String raw, String fieldName, boolean allowZero) {
        if (raw == null || raw.isBlank() || hasControlChars(raw)) {
            throw new ValidationException(fieldName + " is invalid.");
        }
        String trimmed = raw.trim();
        if (!MONEY_PATTERN.matcher(trimmed).matches()) {
            throw new ValidationException(fieldName + " must be a valid decimal amount with at most 2 decimal places.");
        }
        BigDecimal parsed = new BigDecimal(trimmed);
        return requireValidMoney(Money.of(parsed), fieldName, allowZero);
    }

    public static Money requireValidMoney(Money value, String fieldName, boolean allowZero) {
        if (value == null) {
            throw new ValidationException(fieldName + " cannot be null.");
        }
        if (allowZero ? value.isNegative() : !value.isPositive()) {
            throw new ValidationException(fieldName + (allowZero ? " cannot be negative." : " must be greater than zero."));
        }
        if (value.toBigDecimal().compareTo(MAX_MONEY) > 0) {
            throw new ValidationException(fieldName + " exceeds maximum allowed amount.");
        }
        return value;
    }

    public static BigDecimal parseVatRate(String raw) {
        if (raw == null || raw.isBlank() || hasControlChars(raw)) {
            throw new ValidationException("VAT rate is invalid.");
        }
        String trimmed = raw.trim();
        if (!VAT_PATTERN.matcher(trimmed).matches()) {
            throw new ValidationException("VAT rate must be a valid percentage with at most 2 decimal places.");
        }
        return requireValidVatRate(new BigDecimal(trimmed));
    }

    public static BigDecimal requireValidVatRate(BigDecimal value) {
        if (value == null) {
            throw new ValidationException("VAT rate cannot be null.");
        }
        if (value.compareTo(BigDecimal.ZERO) < 0 || value.compareTo(MAX_VAT_PERCENT) > 0) {
            throw new ValidationException("VAT rate must be between 0 and 100 percent.");
        }
        if (value.stripTrailingZeros().scale() > 2) {
            throw new ValidationException("VAT rate can have at most 2 decimal places.");
        }
        return value;
    }

    public static void requireNonNegative(BigDecimal value, String fieldName) {
        if (value == null) {
            throw new ValidationException(fieldName + " cannot be null.");
        }
        if (value.compareTo(BigDecimal.ZERO) < 0) {
            throw new ValidationException(fieldName + " cannot be negative.");
        }
    }

    public static void requireNonNegative(long value, String fieldName) {
        if (value < 0) {
            throw new ValidationException(fieldName + " cannot be negative.");
        }
    }

    public static void requireNonNegative(int value, String fieldName) {
        if (value < 0) {
            throw new ValidationException(fieldName + " cannot be negative.");
        }
    }

    private static boolean hasControlChars(String value) {
        for (int i = 0; i < value.length(); i++) {
            if (Character.isISOControl(value.charAt(i))) {
                return true;
            }
        }
        return false;
    }

    private static int countDigits(String value) {
        int digits = 0;
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (c >= '0' && c <= '9') {
                digits++;
            }
        }
        return digits;
    }
}
