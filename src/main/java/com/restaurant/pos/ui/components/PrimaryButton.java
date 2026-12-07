package com.restaurant.pos.ui.components;

import com.restaurant.pos.ui.theme.AppTheme;

import javax.swing.BorderFactory;
import javax.swing.Icon;
import javax.swing.JButton;
import java.awt.Color;
import java.awt.Cursor;

public final class PrimaryButton extends JButton {

    public PrimaryButton(String text) {
        this(text, null);
    }

    public PrimaryButton(String text, Icon icon) {
        super(text, icon);
        setFont(AppTheme.boldBodyFont());
        setBackground(AppTheme.PRIMARY);
        setForeground(Color.WHITE);
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        setBorder(BorderFactory.createEmptyBorder(8, 18, 8, 18));
    }
}
