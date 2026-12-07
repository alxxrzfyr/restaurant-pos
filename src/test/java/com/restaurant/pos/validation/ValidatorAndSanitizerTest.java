package com.restaurant.pos.validation;

import com.restaurant.pos.exception.ValidationException;
import com.restaurant.pos.model.Money;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ValidatorAndSanitizerTest {

    @Test
    void requireValidUsernameAcceptsAllowedCharactersAndRejectsInvalidInputs() {
        assertDoesNotThrow(() -> Validator.requireValidUsername("cashier_01"));
        assertDoesNotThrow(() -> Validator.requireValidUsername("a.b-c"));
        assertDoesNotThrow(() -> Validator.requireValidUsername("abc"));
        assertDoesNotThrow(() -> Validator.requireValidUsername("a".repeat(50)));

        assertThrows(ValidationException.class, () -> Validator.requireValidUsername(null));
        assertThrows(ValidationException.class, () -> Validator.requireValidUsername(""));
        assertThrows(ValidationException.class, () -> Validator.requireValidUsername("   "));
        assertThrows(ValidationException.class, () -> Validator.requireValidUsername("ab"));
        assertThrows(ValidationException.class, () -> Validator.requireValidUsername("a".repeat(51)));
        assertThrows(ValidationException.class, () -> Validator.requireValidUsername("cashier 01"));
        assertThrows(ValidationException.class, () -> Validator.requireValidUsername("cashier@01"));
        assertThrows(ValidationException.class, () -> Validator.requireValidUsername("cashier!01"));
        assertThrows(ValidationException.class, () -> Validator.requireValidUsername("123"));
        assertThrows(ValidationException.class, () -> Validator.requireValidUsername("---"));
        assertThrows(ValidationException.class, () -> Validator.requireValidUsername("___"));
        assertThrows(ValidationException.class, () -> Validator.requireValidUsername(".admin"));
        assertThrows(ValidationException.class, () -> Validator.requireValidUsername("admin."));
    }

    @Test
    void requireValidNameAcceptsAllowedCharactersAndRejectsInvalidInputs() {
        assertDoesNotThrow(() -> Validator.requireValidName("Chicken Burger", "Item name"));
        assertDoesNotThrow(() -> Validator.requireValidName("Halo-Halo & Ice Cream (Large)", "Item name"));
        assertDoesNotThrow(() -> Validator.requireValidName("O'Connor's Steak, Jr.", "Item name"));
        assertDoesNotThrow(() -> Validator.requireValidName("Café Latte", "Item name"));
        assertDoesNotThrow(() -> Validator.requireValidName("a".repeat(100), "Item name"));

        assertThrows(ValidationException.class, () -> Validator.requireValidName(null, "Item name"));
        assertThrows(ValidationException.class, () -> Validator.requireValidName("", "Item name"));
        assertThrows(ValidationException.class, () -> Validator.requireValidName("   ", "Item name"));
        assertThrows(ValidationException.class, () -> Validator.requireValidName("a".repeat(101), "Item name"));
        assertThrows(ValidationException.class, () -> Validator.requireValidName("Burger@Home", "Item name"));
        assertThrows(ValidationException.class, () -> Validator.requireValidName("Item#1", "Item name"));
        assertThrows(ValidationException.class, () -> Validator.requireValidName("<script>", "Item name"));
        assertThrows(ValidationException.class, () -> Validator.requireValidName("12345", "Item name"));
        assertThrows(ValidationException.class, () -> Validator.requireValidName("---", "Item name"));
        assertThrows(ValidationException.class, () -> Validator.requireValidName("...", "Item name"));
        assertThrows(ValidationException.class, () -> Validator.requireValidName("Burger\n", "Item name"));
    }

    @Test
    void requireValidPasswordRejectsBlankControlCharsAndOutOfRangeLengths() {
        assertDoesNotThrow(() -> Validator.requireValidPassword("pass word".toCharArray()));
        assertDoesNotThrow(() -> Validator.requireValidPassword("a".repeat(6).toCharArray()));
        assertDoesNotThrow(() -> Validator.requireValidPassword("a".repeat(128).toCharArray()));

        assertThrows(ValidationException.class, () -> Validator.requireValidPassword(null));
        assertThrows(ValidationException.class, () -> Validator.requireValidPassword("      ".toCharArray()));
        assertThrows(ValidationException.class, () -> Validator.requireValidPassword("pass\n12".toCharArray()));
        assertThrows(ValidationException.class, () -> Validator.requireValidPassword("12345".toCharArray()));
        assertThrows(ValidationException.class, () -> Validator.requireValidPassword("a".repeat(129).toCharArray()));
    }

    @Test
    void parseMoneyValidatesFormatRangeAndZeroPolicy() {
        assertEquals(Money.of(new BigDecimal("30.00")), Validator.parseMoney("30", "Amount", false));
        assertEquals(Money.of(new BigDecimal("30.50")), Validator.parseMoney("30.5", "Amount", false));
        assertEquals(Money.of(new BigDecimal("30.50")), Validator.parseMoney("30.50", "Amount", false));
        assertEquals(Money.of(new BigDecimal("9999999.99")), Validator.parseMoney("9999999.99", "Amount", false));
        assertEquals(Money.ZERO, Validator.parseMoney("0", "Amount", true));

        assertThrows(ValidationException.class, () -> Validator.parseMoney("abc", "Amount", false));
        assertThrows(ValidationException.class, () -> Validator.parseMoney("30$", "Amount", false));
        assertThrows(ValidationException.class, () -> Validator.parseMoney("-5", "Amount", true));
        assertThrows(ValidationException.class, () -> Validator.parseMoney("0", "Amount", false));
        assertThrows(ValidationException.class, () -> Validator.parseMoney("30.123", "Amount", false));
        assertThrows(ValidationException.class, () -> Validator.parseMoney("1e5", "Amount", false));
        assertThrows(ValidationException.class, () -> Validator.parseMoney("10000000.00", "Amount", false));
    }

    @Test
    void parseVatRateValidatesRangeAndPrecision() {
        assertEquals(0, BigDecimal.ZERO.compareTo(Validator.parseVatRate("0")));
        assertEquals(0, new BigDecimal("12").compareTo(Validator.parseVatRate("12")));
        assertEquals(0, new BigDecimal("7.5").compareTo(Validator.parseVatRate("7.5")));
        assertEquals(0, new BigDecimal("12.50").compareTo(Validator.parseVatRate("12.50")));
        assertEquals(0, new BigDecimal("100").compareTo(Validator.parseVatRate("100")));

        assertThrows(ValidationException.class, () -> Validator.parseVatRate("-1"));
        assertThrows(ValidationException.class, () -> Validator.parseVatRate("100.01"));
        assertThrows(ValidationException.class, () -> Validator.parseVatRate("12.345"));
        assertThrows(ValidationException.class, () -> Validator.parseVatRate("abc"));
        assertThrows(ValidationException.class, () -> Validator.parseVatRate("1e1"));
    }

    @Test
    void requireValidReasonRequiresLengthAndLettersWithoutControlChars() {
        assertEquals("Customer changed mind", Validator.requireValidReason("  Customer changed mind  ", "Void reason"));

        assertThrows(ValidationException.class, () -> Validator.requireValidReason(null, "Void reason"));
        assertThrows(ValidationException.class, () -> Validator.requireValidReason("   ", "Void reason"));
        assertThrows(ValidationException.class, () -> Validator.requireValidReason("ok", "Void reason"));
        assertThrows(ValidationException.class, () -> Validator.requireValidReason("a".repeat(201), "Void reason"));
        assertThrows(ValidationException.class, () -> Validator.requireValidReason("12345", "Void reason"));
        assertThrows(ValidationException.class, () -> Validator.requireValidReason("---", "Void reason"));
        assertThrows(ValidationException.class, () -> Validator.requireValidReason("Bad\nreason", "Void reason"));
    }

    @Test
    void requireOptionalTableNumberNormalizesBlankAndRejectsInvalidValues() {
        assertNull(Validator.requireOptionalTableNumber(null));
        assertNull(Validator.requireOptionalTableNumber(""));
        assertNull(Validator.requireOptionalTableNumber("   "));
        assertEquals("Table #4-A", Validator.requireOptionalTableNumber("  Table #4-A  "));
        assertEquals("12", Validator.requireOptionalTableNumber("12"));

        assertThrows(ValidationException.class, () -> Validator.requireOptionalTableNumber("-5"));
        assertThrows(ValidationException.class, () -> Validator.requireOptionalTableNumber("Table$1"));
        assertThrows(ValidationException.class, () -> Validator.requireOptionalTableNumber("T1\n"));
        assertThrows(ValidationException.class, () -> Validator.requireOptionalTableNumber("A".repeat(17)));
    }

    @Test
    void requireOptionalPhoneNormalizesBlankAndValidatesDigitsAndCharacters() {
        assertEquals("", Validator.requireOptionalPhone(null));
        assertEquals("", Validator.requireOptionalPhone(""));
        assertEquals("", Validator.requireOptionalPhone("   "));
        assertEquals("+63 (917) 123-4567", Validator.requireOptionalPhone("  +63 (917) 123-4567  "));
        assertEquals("09175550101", Validator.requireOptionalPhone("09175550101"));

        assertThrows(ValidationException.class, () -> Validator.requireOptionalPhone("abc"));
        assertThrows(ValidationException.class, () -> Validator.requireOptionalPhone("123456"));
        assertThrows(ValidationException.class, () -> Validator.requireOptionalPhone("09175550101\n"));
        assertThrows(ValidationException.class, () -> Validator.requireOptionalPhone("1".repeat(31)));
    }

    @Test
    void requireNonNegativeRejectsNullAndNegativeValues() {
        assertDoesNotThrow(() -> Validator.requireNonNegative(BigDecimal.ZERO, "Price"));
        assertDoesNotThrow(() -> Validator.requireNonNegative(0L, "Count"));
        assertDoesNotThrow(() -> Validator.requireNonNegative(0, "Qty"));

        assertThrows(ValidationException.class, () -> Validator.requireNonNegative((BigDecimal) null, "Price"));
        assertThrows(ValidationException.class, () -> Validator.requireNonNegative(new BigDecimal("-0.01"), "Price"));
        assertThrows(ValidationException.class, () -> Validator.requireNonNegative(-1L, "Count"));
        assertThrows(ValidationException.class, () -> Validator.requireNonNegative(-1, "Qty"));
    }

    @Test
    void csvSanitizerPrefixesFormulaTriggerCharsAndLeavesNormalTextUntouched() {
        assertEquals("", CsvSanitizer.sanitize(null));
        assertEquals("", CsvSanitizer.sanitize(""));

        assertEquals("'=SUM(A1:A2)", CsvSanitizer.sanitize("=SUM(A1:A2)"));
        assertEquals("'+1+2", CsvSanitizer.sanitize("+1+2"));
        assertEquals("'-100.00", CsvSanitizer.sanitize("-100.00"));
        assertEquals("'@cmd", CsvSanitizer.sanitize("@cmd"));
        assertEquals("'\tindented", CsvSanitizer.sanitize("\tindented"));
        assertEquals("'\rreturn", CsvSanitizer.sanitize("\rreturn"));
        assertEquals("'\nline", CsvSanitizer.sanitize("\nline"));
        assertEquals("' =CMD", CsvSanitizer.sanitize(" =CMD"));

        assertEquals("Burger", CsvSanitizer.sanitize("Burger"));
        assertEquals("123.45", CsvSanitizer.sanitize(new BigDecimal("123.45")));
        assertEquals("A=B+C-D@E", CsvSanitizer.sanitize("A=B+C-D@E"));

        Object[] sanitized = CsvSanitizer.sanitizeArray("=1+1", "Burger", null, "-5");
        assertArrayEquals(new Object[]{"'=1+1", "Burger", "", "'-5"}, sanitized);
    }
}
