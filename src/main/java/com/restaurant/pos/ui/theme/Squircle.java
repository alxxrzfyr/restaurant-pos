package com.restaurant.pos.ui.theme;

import java.awt.Color;
import java.awt.Component;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Insets;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.geom.Path2D;
import javax.swing.border.AbstractBorder;
import javax.swing.border.Border;

public final class Squircle {

    public static final int PANEL_RADIUS = 16;
    public static final int CONTROL_RADIUS = 10;
    private static final double DIAGONAL = 1 - Math.pow(0.5, 0.25);

    private Squircle() {
    }

    public static Shape shape(double x, double y, double width, double height, double radius) {
        Path2D path = new Path2D.Double();
        double r = Math.max(0, Math.min(radius, Math.min(width, height) / 2));
        double right = x + width;
        double bottom = y + height;
        path.moveTo(x + r, y);
        path.lineTo(right - r, y);
        corner(path, right, y, r, -1, 1, false);
        path.lineTo(right, bottom - r);
        corner(path, right, bottom, r, -1, -1, true);
        path.lineTo(x + r, bottom);
        corner(path, x, bottom, r, 1, -1, false);
        path.lineTo(x, y + r);
        corner(path, x, y, r, 1, 1, true);
        path.closePath();
        return path;
    }

    private static void corner(Path2D path, double x, double y, double radius,
                               int horizontal, int vertical, boolean transpose) {
        double rx = horizontal * radius;
        double ry = vertical * radius;
        double d = DIAGONAL;
        // Collinear controls at the straight edges bring curvature to zero at each join.
        curve(path, x, y, rx, ry, transpose, .60, 0, 2 * d, 0, d, d);
        curve(path, x, y, rx, ry, transpose, 0, 2 * d, 0, .60, 0, 1);
    }

    private static void curve(Path2D path, double x, double y, double rx, double ry, boolean transpose,
                              double a, double b, double c, double d, double e, double f) {
        path.curveTo(x + rx * (transpose ? b : a), y + ry * (transpose ? a : b),
                x + rx * (transpose ? d : c), y + ry * (transpose ? c : d),
                x + rx * (transpose ? f : e), y + ry * (transpose ? e : f));
    }

    public static void fill(Graphics graphics, int x, int y, int width, int height, int radius, Color color) {
        if (width <= 0 || height <= 0) {
            return;
        }
        Graphics2D g = (Graphics2D) graphics.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setColor(color);
        g.fill(shape(x, y, width, height, radius));
        g.dispose();
    }

    public static Border border(Color color, int radius) {
        return new AbstractBorder() {
            @Override
            public Insets getBorderInsets(Component component, Insets insets) {
                insets.set(1, 1, 1, 1);
                return insets;
            }

            @Override
            public void paintBorder(Component component, Graphics graphics, int x, int y, int width, int height) {
                if (width <= 1 || height <= 1) {
                    return;
                }
                Graphics2D g = (Graphics2D) graphics.create();
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g.setColor(color);
                g.draw(shape(x + .5, y + .5, width - 1, height - 1, radius));
                g.dispose();
            }
        };
    }
}
