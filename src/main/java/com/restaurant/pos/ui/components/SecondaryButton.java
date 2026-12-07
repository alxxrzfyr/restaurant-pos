package com.restaurant.pos.ui.components;

import com.restaurant.pos.ui.theme.AppTheme;

import javax.swing.BorderFactory;
import javax.swing.Icon;
import javax.swing.JButton;
import java.awt.Cursor;

public final class SecondaryButton extends JButton {

    public SecondaryButton(String text) {
        this(text, null);
    }

    public SecondaryButton(String text, Icon icon) {
        super(text, icon);
        setFont(AppTheme.bodyFont());
        setBackground(AppTheme.CARD);
        setForeground(AppTheme.TEXT_PRIMARY);
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        setBorder(BorderFactory.createEmptyBorder(8, 16, 8, 16));
    }
}
