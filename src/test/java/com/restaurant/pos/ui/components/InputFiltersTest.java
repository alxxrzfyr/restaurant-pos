package com.restaurant.pos.ui.components;

import org.junit.jupiter.api.Test;

import javax.swing.JTextField;
import javax.swing.text.BadLocationException;

import static org.junit.jupiter.api.Assertions.assertEquals;

class InputFiltersTest {

    @Test
    void decimalFilterAllowsValidAmountsAndBlocksInvalidCharactersAndOverflow() throws BadLocationException {
        JTextField field = new JTextField();
        InputFilters.decimal(field, 7, 2);

        field.setText("123.45");
        assertEquals("123.45", field.getText());

        field.setText("");
        field.setText("abc");
        assertEquals("", field.getText());

        field.setText("$@!");
        assertEquals("", field.getText());

        field.setText("-5");
        assertEquals("", field.getText());

        field.setText("1e5");
        assertEquals("", field.getText());

        field.setText("12.3.4");
        assertEquals("", field.getText());

        field.setText("12.345");
        assertEquals("", field.getText());

        field.setText("12345678");
        assertEquals("", field.getText());

        field.setText("12.3");
        field.getDocument().insertString(4, ".4", null);
        assertEquals("12.3", field.getText());

        field.setText("12.34");
        field.getDocument().insertString(5, "5", null);
        assertEquals("12.34", field.getText());

        field.setText("1234567");
        field.getDocument().insertString(7, "8", null);
        assertEquals("1234567", field.getText());
    }

    @Test
    void maxLengthFilterCapsLengthAndBlocksControlChars() throws BadLocationException {
        JTextField field = new JTextField();
        InputFilters.maxLength(field, 5);

        field.setText("abcde");
        assertEquals("abcde", field.getText());

        field.getDocument().insertString(5, "f", null);
        assertEquals("abcde", field.getText());

        field.setText("abcdef");
        assertEquals("abcde", field.getText());

        field.setText("");
        field.setText("ab\nc");
        assertEquals("", field.getText());
    }

    @Test
    void phoneFilterAllowsFormattedPhoneNumbersAndBlocksLetters() {
        JTextField field = new JTextField();
        InputFilters.phone(field, 20);

        field.setText("+63 (917) 123-4567");
        assertEquals("+63 (917) 123-4567", field.getText());

        field.setText("");
        field.setText("abc");
        assertEquals("", field.getText());
    }

    @Test
    void tableNumberFilterAllowsValidTableLabelsAndBlocksLeadingDashAndSymbols() {
        JTextField field = new JTextField();
        InputFilters.tableNumber(field, 16);

        field.setText("Table #4-A");
        assertEquals("Table #4-A", field.getText());

        field.setText("");
        field.setText("-5");
        assertEquals("", field.getText());

        field.setText("$");
        assertEquals("", field.getText());

        field.setText("Table$1");
        assertEquals("", field.getText());
    }

    @Test
    void usernameFilterAllowsAllowedCharsAndBlocksSpacesAndAtSign() {
        JTextField field = new JTextField();
        InputFilters.username(field, 20);

        field.setText("cashier_01");
        assertEquals("cashier_01", field.getText());

        field.setText("");
        field.setText("a b");
        assertEquals("", field.getText());

        field.setText("@");
        assertEquals("", field.getText());

        field.setText("user@pos");
        assertEquals("", field.getText());
    }
}
