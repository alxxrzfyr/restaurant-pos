package com.restaurant.pos.ui.theme;

import com.formdev.flatlaf.FlatLaf;
import com.formdev.flatlaf.FlatLightLaf;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GraphicsEnvironment;
import java.awt.Insets;
import java.util.Arrays;
import java.util.Map;
import javax.swing.UIManager;

public final class AppTheme {

    public static final Color BACKGROUND = Color.decode("#F1F3F7");
    public static final Color CARD = Color.decode("#FFFFFF");
    public static final Color PRIMARY = Color.decode("#2659B5");
    public static final Color ACCENT = PRIMARY;
    public static final Color ACCENT_SUBTLE = Color.decode("#ECF2FB");
    public static final Color SIDEBAR = Color.decode("#223C62");
    public static final Color SIDEBAR_FOCUS = Color.decode("#304C73");
    public static final Color SIDEBAR_SEPARATOR = Color.decode("#49617E");
    public static final Color SIDEBAR_TEXT = Color.decode("#F1F5FC");
    public static final Color SIDEBAR_MUTED = Color.decode("#CFDCEF");

    public static final Color SUCCESS = Color.decode("#245543");
    public static final Color SUCCESS_BG = Color.decode("#E8F4ED");
    public static final Color SUCCESS_BORDER = Color.decode("#BBDAC9");

    public static final Color WARNING = Color.decode("#855010");
    public static final Color WARNING_BG = Color.decode("#FFFBEB");
    public static final Color WARNING_BORDER = Color.decode("#FDE68A");

    public static final Color DANGER = Color.decode("#A1323C");
    public static final Color DANGER_BG = Color.decode("#FAEAEC");
    public static final Color DANGER_BORDER = Color.decode("#ECC8CD");

    public static final Color BORDER = Color.decode("#D9E0E9");
    public static final Color BORDER_SUBTLE = Color.decode("#EEF2F7");
    public static final Color TEXT_PRIMARY = Color.decode("#18243A");
    public static final Color TEXT_SECONDARY = Color.decode("#46566D");
    public static final Color TEXT_MUTED = Color.decode("#58677D");

    public static final int FONT_SIZE_DASHBOARD_TITLE = 22;
    public static final int FONT_SIZE_PAGE_TITLE = 18;
    public static final int FONT_SIZE_SECTION_HEADER = 15;
    public static final int FONT_SIZE_TABLE_HEADER = 13;
    public static final int FONT_SIZE_BODY = 13;
    public static final int FONT_SIZE_CAPTION = 12;
    public static final int FONT_SIZE_BADGE = 11;

    private static final String FONT_FAMILY = Arrays.stream(
                    GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames())
            .filter("Segoe UI"::equalsIgnoreCase)
            .findFirst()
            .orElse(Font.SANS_SERIF);

    private AppTheme() {
    }

    public static void install() {
        FlatLaf.setGlobalExtraDefaults(Map.of(
                "@background", "#F1F3F7",
                "@foreground", "#18243A",
                "@accentColor", "#2659B5"));
        FlatLightLaf.setup();

        UIManager.put("defaultFont", bodyFont());
        UIManager.put("ButtonUI", SquircleButtonUI.class.getName());
        UIManager.put("Button.border", new SquircleButtonBorder());
        UIManager.put("Component.arc", 12);
        UIManager.put("Button.arc", 12);
        UIManager.put("Button.margin", new Insets(8, 16, 8, 16));
        UIManager.put("Button.iconTextGap", 8);
        UIManager.put("Button.background", CARD);
        UIManager.put("Button.foreground", TEXT_PRIMARY);
        UIManager.put("Button.disabledBackground", BORDER_SUBTLE);
        UIManager.put("Button.disabledText", TEXT_MUTED);
        UIManager.put("Button.borderColor", BORDER);
        UIManager.put("Button.rollover", false);
        UIManager.put("ToggleButton.rollover", false);
        UIManager.put("CheckBox.rollover", false);
        UIManager.put("RadioButton.rollover", false);
        UIManager.put("Button.default.background", PRIMARY);
        UIManager.put("Button.default.foreground", Color.WHITE);
        UIManager.put("Button.default.focusedBackground", PRIMARY);
        UIManager.put("Button.default.focusedForeground", Color.WHITE);
        UIManager.put("Button.default.pressedForeground", Color.WHITE);
        UIManager.put("Button.default.borderColor", PRIMARY);
        UIManager.put("TextComponent.arc", 12);
        UIManager.put("TextComponent.margin", new Insets(6, 12, 6, 12));
        UIManager.put("ProgressBar.arc", 8);
        UIManager.put("CheckBox.arc", 4);
        UIManager.put("ScrollBar.thumbArc", 6);
        UIManager.put("ScrollBar.width", 10);
        UIManager.put("TabbedPane.tabArc", 8);
        UIManager.put("TabbedPane.showTabSeparators", false);
        UIManager.put("TabbedPane.underlineColor", ACCENT);
        UIManager.put("TabbedPane.tabInsets", new Insets(10, 20, 10, 20));
        UIManager.put("Table.selectionBackground", ACCENT_SUBTLE);
        UIManager.put("Table.selectionForeground", TEXT_PRIMARY);
        UIManager.put("Table.gridColor", BORDER_SUBTLE);
        UIManager.put("Table.rowHeight", 38);
        UIManager.put("Table.intercellSpacing", new Dimension(0, 1));
        UIManager.put("TableHeader.bottomSeparatorColor", BORDER);
        UIManager.put("TableHeader.separatorColor", BORDER_SUBTLE);
        UIManager.put("TableHeader.height", 40);
    }

    public static Font titleFont(int size) {
        return new Font(FONT_FAMILY, Font.BOLD, size);
    }

    public static Font sectionFont(int size) {
        return new Font(FONT_FAMILY, Font.BOLD, size);
    }

    public static Font mediumFont(int size) {
        return new Font(FONT_FAMILY, Font.PLAIN, size);
    }

    public static Font bodyFont() {
        return new Font(FONT_FAMILY, Font.PLAIN, FONT_SIZE_BODY);
    }

    public static Font boldBodyFont() {
        return new Font(FONT_FAMILY, Font.BOLD, FONT_SIZE_BODY);
    }

    public static Font captionFont() {
        return new Font(FONT_FAMILY, Font.PLAIN, FONT_SIZE_CAPTION);
    }

    public static Font badgeFont() {
        return new Font(FONT_FAMILY, Font.BOLD, FONT_SIZE_BADGE);
    }

    public static Font monoFont(int size) {
        return new Font(Font.MONOSPACED, Font.PLAIN, size);
    }
}
