package com.restaurant.pos.ui.theme;

import com.formdev.flatlaf.ui.FlatButtonBorder;

import java.awt.Component;
import java.awt.Graphics;

public final class SquircleButtonBorder extends FlatButtonBorder {

    @Override
    public void paintBorder(Component component, Graphics graphics, int x, int y, int width, int height) {
        if (SquircleButtonUI.usesNativeBackground(component)) {
            super.paintBorder(component, graphics, x, y, width, height);
        }
    }
}
