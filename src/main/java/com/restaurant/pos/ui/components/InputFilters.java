package com.restaurant.pos.ui.components;

import javax.swing.AbstractAction;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JRootPane;
import javax.swing.KeyStroke;
import javax.swing.text.AbstractDocument;
import javax.swing.text.AttributeSet;
import javax.swing.text.BadLocationException;
import javax.swing.text.Document;
import javax.swing.text.DocumentFilter;
import javax.swing.text.JTextComponent;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.util.function.Predicate;

public final class InputFilters {

    private InputFilters() {}

    public static void maxLength(JTextComponent field, int maxLength) {
        attach(field, candidate -> candidate.length() <= maxLength);
    }

    public static void decimal(JTextComponent field, int maxIntegerDigits, int maxDecimalDigits) {
        attach(field, candidate -> isValidDecimal(candidate, maxIntegerDigits, maxDecimalDigits));
    }

    public static void phone(JTextComponent field, int maxLength) {
        attach(field, candidate -> candidate.length() <= maxLength && allCharsMatch(candidate, InputFilters::isPhoneChar));
    }

    public static void tableNumber(JTextComponent field, int maxLength) {
        attach(field, candidate -> candidate.length() <= maxLength
                && (candidate.isEmpty() || candidate.charAt(0) != '-')
                && allCharsMatch(candidate, InputFilters::isTableNumberChar));
    }

    public static void username(JTextComponent field, int maxLength) {
        attach(field, candidate -> candidate.length() <= maxLength && allCharsMatch(candidate, InputFilters::isUsernameChar));
    }

    public static void bindEscapeToDispose(JDialog dialog) {
        if (dialog == null) {
            return;
        }
        JRootPane rootPane = dialog.getRootPane();
        if (rootPane == null) {
            return;
        }
        rootPane.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW)
                .put(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), "ESCAPE_DISPOSE");
        rootPane.getActionMap().put("ESCAPE_DISPOSE", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                dialog.dispose();
            }
        });
    }

    public static String safeErrorMessage(Throwable ex, String fallback) {
        if (ex != null && ex.getMessage() != null && !ex.getMessage().isBlank()) {
            return ex.getMessage().trim();
        }
        return fallback;
    }

    private static void attach(JTextComponent field, Predicate<String> validator) {
        if (field == null) {
            return;
        }
        if (field.getDocument() instanceof AbstractDocument doc) {
            doc.setDocumentFilter(new PredicateDocumentFilter(validator));
        }
    }

    private static boolean containsControlChar(String text) {
        for (int i = 0; i < text.length(); i++) {
            if (Character.isISOControl(text.charAt(i))) {
                return true;
            }
        }
        return false;
    }

    private static boolean allCharsMatch(String text, CharPredicate predicate) {
        for (int i = 0; i < text.length(); i++) {
            if (!predicate.test(text.charAt(i))) {
                return false;
            }
        }
        return true;
    }

    private static boolean isValidDecimal(String text, int maxIntegerDigits, int maxDecimalDigits) {
        if (text.isEmpty()) {
            return true;
        }
        int dotIndex = -1;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '.') {
                if (dotIndex >= 0 || maxDecimalDigits <= 0) {
                    return false;
                }
                dotIndex = i;
            } else if (c < '0' || c > '9') {
                return false;
            }
        }
        if (dotIndex < 0) {
            return text.length() <= maxIntegerDigits;
        }
        int intLen = dotIndex;
        int decLen = text.length() - dotIndex - 1;
        return intLen <= maxIntegerDigits && decLen <= maxDecimalDigits;
    }

    private static boolean isPhoneChar(char c) {
        return (c >= '0' && c <= '9') || c == ' ' || c == '+' || c == '-' || c == '(' || c == ')';
    }

    private static boolean isTableNumberChar(char c) {
        return (c >= 'a' && c <= 'z')
                || (c >= 'A' && c <= 'Z')
                || (c >= '0' && c <= '9')
                || c == ' '
                || c == '#'
                || c == '-';
    }

    private static boolean isUsernameChar(char c) {
        return (c >= 'a' && c <= 'z')
                || (c >= 'A' && c <= 'Z')
                || (c >= '0' && c <= '9')
                || c == '_'
                || c == '.'
                || c == '-';
    }

    @FunctionalInterface
    private interface CharPredicate {
        boolean test(char c);
    }

    private static final class PredicateDocumentFilter extends DocumentFilter {

        private final Predicate<String> validator;

        private PredicateDocumentFilter(Predicate<String> validator) {
            this.validator = validator;
        }

        @Override
        public void insertString(FilterBypass fb, int offset, String string, AttributeSet attr)
                throws BadLocationException {
            replace(fb, offset, 0, string, attr);
        }

        @Override
        public void replace(FilterBypass fb, int offset, int length, String text, AttributeSet attrs)
                throws BadLocationException {
            String replacement = text == null ? "" : text;
            if (containsControlChar(replacement)) {
                return;
            }
            Document doc = fb.getDocument();
            String current = doc.getText(0, doc.getLength());
            String candidate = current.substring(0, offset) + replacement + current.substring(offset + length);
            if (!containsControlChar(candidate) && validator.test(candidate)) {
                super.replace(fb, offset, length, replacement, attrs);
            }
        }

        @Override
        public void remove(FilterBypass fb, int offset, int length) throws BadLocationException {
            Document doc = fb.getDocument();
            String current = doc.getText(0, doc.getLength());
            String candidate = current.substring(0, offset) + current.substring(offset + length);
            if (!validator.test(current) || (!containsControlChar(candidate) && validator.test(candidate))) {
                super.remove(fb, offset, length);
            }
        }
    }
}
