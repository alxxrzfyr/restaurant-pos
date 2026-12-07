package com.restaurant.pos.ui.components;

import com.restaurant.pos.ui.theme.AppTheme;
import com.restaurant.pos.ui.theme.Squircle;

import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Graphics;
import javax.swing.BorderFactory;
import javax.swing.Icon;
import javax.swing.JToggleButton;
import javax.swing.SwingConstants;

public final class NavButton extends JToggleButton {

    private static final int HEIGHT = 42;

    private final Icon inactiveIcon;
    private final Icon activeIcon;

    public NavButton(String label, Icon inactiveIcon, Icon activeIcon) {
        super(label);
        this.inactiveIcon = inactiveIcon;
        this.activeIcon = activeIcon != null ? activeIcon : inactiveIcon;

        setIconTextGap(12);
        setHorizontalAlignment(SwingConstants.LEFT);
        setFocusPainted(false);
        setRolloverEnabled(false);
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        setPreferredSize(new Dimension(224, HEIGHT));
        setMaximumSize(new Dimension(Integer.MAX_VALUE, HEIGHT));
        setBorder(BorderFactory.createEmptyBorder(0, 20, 0, 16));
        setContentAreaFilled(false);
        updateSelectionStyle();
        addItemListener(event -> updateSelectionStyle());
    }

    private void updateSelectionStyle() {
        setForeground(isSelected() ? AppTheme.SIDEBAR : AppTheme.SIDEBAR_TEXT);
        setFont(isSelected() ? AppTheme.boldBodyFont() : AppTheme.bodyFont());
        setIcon(isSelected() ? activeIcon : inactiveIcon);
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        int inset = 10;
        if (isSelected() || hasFocus()) {
            Squircle.fill(graphics, inset, 2, getWidth() - inset * 2, getHeight() - 4,
                    Squircle.CONTROL_RADIUS, isSelected() ? AppTheme.CARD : AppTheme.SIDEBAR_FOCUS);
        }
        if (hasFocus() && isSelected()) {
            Squircle.border(AppTheme.SIDEBAR_MUTED, Squircle.CONTROL_RADIUS)
                    .paintBorder(this, graphics, inset + 2, 4, getWidth() - inset * 2 - 4, getHeight() - 8);
        }
        super.paintComponent(graphics);
    }
}
