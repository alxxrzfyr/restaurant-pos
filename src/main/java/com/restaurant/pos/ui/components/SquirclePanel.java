package com.restaurant.pos.ui.components;

import com.restaurant.pos.ui.theme.AppTheme;
import com.restaurant.pos.ui.theme.Squircle;

import java.awt.Graphics;
import java.awt.LayoutManager;
import javax.swing.JPanel;

public class SquirclePanel extends JPanel {

    @SuppressWarnings("this-escape")
    public SquirclePanel(LayoutManager layout) {
        super(layout);
        setOpaque(false);
        setBackground(AppTheme.CARD);
        setBorder(Squircle.border(AppTheme.BORDER, Squircle.PANEL_RADIUS));
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        Squircle.fill(graphics, 0, 0, getWidth(), getHeight(), Squircle.PANEL_RADIUS, getBackground());
    }
}
