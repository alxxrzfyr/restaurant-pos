package com.restaurant.pos.ui.theme;

import com.formdev.flatlaf.FlatClientProperties;
import com.formdev.flatlaf.ui.FlatButtonUI;
import com.formdev.flatlaf.ui.FlatUIUtils;
import com.formdev.flatlaf.util.UIScale;

import java.awt.Color;
import java.awt.Component;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.UIManager;
import javax.swing.plaf.ComponentUI;

public final class SquircleButtonUI extends FlatButtonUI {

    private SquircleButtonUI() {
        super(false);
    }

    public static ComponentUI createUI(JComponent component) {
        return new SquircleButtonUI();
    }

    @Override
    protected void installDefaults(javax.swing.AbstractButton button) {
        super.installDefaults(button);
        button.setRolloverEnabled(false);
    }

    @Override
    protected void paintBackground(Graphics graphics, JComponent component) {
        if (usesNativeBackground(component)) {
            super.paintBackground(graphics, component);
            return;
        }

        int radius = UIScale.scale(Squircle.CONTROL_RADIUS);
        float inset = FlatUIUtils.getBorderFocusWidth(component);
        double width = component.getWidth() - inset * 2;
        double height = component.getHeight() - inset * 2;
        if (width <= 1 || height <= 1) {
            return;
        }

        Graphics2D g = (Graphics2D) graphics.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        var shape = Squircle.shape(inset + .5, inset + .5, width - 1, height - 1, radius);
        g.setColor(actionBackground((JButton) component));
        g.fill(shape);
        if (component.isEnabled() && component.hasFocus()) {
            g.setColor(AppTheme.ACCENT);
        } else {
            g.setColor(AppTheme.BORDER);
        }
        g.draw(shape);
        g.dispose();
    }

    private Color actionBackground(JButton button) {
        if (!button.isEnabled()) {
            return UIManager.getColor("Button.disabledBackground");
        }
        Color base = getBackgroundBase(button, button.isDefaultButton());
        return button.getModel().isArmed() && button.getModel().isPressed() ? blendTowardInk(base, 0.12) : base;
    }

    private static Color blendTowardInk(Color color, double amount) {
        Color ink = AppTheme.TEXT_PRIMARY;
        return new Color(
                (int) Math.round(color.getRed() + (ink.getRed() - color.getRed()) * amount),
                (int) Math.round(color.getGreen() + (ink.getGreen() - color.getGreen()) * amount),
                (int) Math.round(color.getBlue() + (ink.getBlue() - color.getBlue()) * amount));
    }

    static boolean usesNativeBackground(Component component) {
        if (!(component instanceof JComponent control)) {
            return true;
        }
        Object type = control.getClientProperty(FlatClientProperties.BUTTON_TYPE);
        return control.getParent() instanceof javax.swing.JToolBar
                || FlatClientProperties.BUTTON_TYPE_TOOLBAR_BUTTON.equals(type)
                || FlatClientProperties.BUTTON_TYPE_BORDERLESS.equals(type)
                || FlatClientProperties.BUTTON_TYPE_HELP.equals(type);
    }
}
