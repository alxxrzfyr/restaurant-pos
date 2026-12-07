package com.restaurant.pos.util;

public final class PdfTextSanitizer {

    private PdfTextSanitizer() {
    }

    public static String sanitize(String text) {
        if (text == null || text.isEmpty()) {
            return "";
        }
        String replaced = text.replace("\u20B1", "PHP ");
        StringBuilder sb = new StringBuilder(replaced.length());
        for (int i = 0; i < replaced.length(); ) {
            int cp = replaced.codePointAt(i);
            i += Character.charCount(cp);
            if (cp == '\t') {
                sb.append("    ");
            } else if (cp == '\r' || cp == '\n') {
                sb.append(' ');
            } else if (cp == '\u00A0') {
                sb.append(' ');
            } else if (cp == '\u00AD' || cp == '\u2013' || cp == '\u2014') {
                sb.append('-');
            } else if (cp == '\u2018' || cp == '\u2019') {
                sb.append('\'');
            } else if (cp == '\u201C' || cp == '\u201D') {
                sb.append('"');
            } else if ((cp >= 0x20 && cp <= 0x7E) || (cp >= 0xA0 && cp <= 0xFF)) {
                sb.append((char) cp);
            } else {
                sb.append('?');
            }
        }
        return sb.toString();
    }
}
