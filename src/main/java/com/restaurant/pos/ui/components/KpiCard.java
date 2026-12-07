package com.restaurant.pos.ui.components;

import com.restaurant.pos.ui.theme.AppTheme;
import net.miginfocom.swing.MigLayout;

import javax.swing.Icon;
import javax.swing.JLabel;
import javax.swing.JPanel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;

public final class KpiCard extends SquirclePanel {

    private final JLabel titleLabel = new JLabel();
    private final JLabel valueLabel = new JLabel("0");
    private final JLabel iconLabel = new JLabel();

    public KpiCard(String label, Icon icon) {
        super(new MigLayout("insets 12 14 12 14, fillx, wrap 1", "[grow, fill]", "[]4[]"));

        setPreferredSize(new Dimension(160, 114));
        setMinimumSize(new Dimension(130, 108));

        JPanel topRow = new JPanel(new MigLayout("insets 0, fillx", "[grow][]"));
        topRow.setOpaque(false);

        titleLabel.setText(label != null ? label : "");
        titleLabel.setFont(AppTheme.mediumFont(AppTheme.FONT_SIZE_CAPTION));
        titleLabel.setForeground(AppTheme.TEXT_SECONDARY);
        topRow.add(titleLabel, "growx, aligny center");

        JPanel iconBadge = new JPanel(new BorderLayout()) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(Color.decode("#F1F5F9"));
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), 6, 6);
                g2.dispose();
                super.paintComponent(g);
            }
        };
        iconBadge.setOpaque(false);
        iconBadge.setPreferredSize(new Dimension(26, 26));
        iconBadge.add(iconLabel, BorderLayout.CENTER);
        iconLabel.setHorizontalAlignment(JLabel.CENTER);

        if (icon != null) {
            iconLabel.setIcon(icon);
            topRow.add(iconBadge, "w 26!, h 26!");
        }

        add(topRow, "growx");

        valueLabel.setFont(AppTheme.titleFont(21));
        valueLabel.setForeground(AppTheme.TEXT_PRIMARY);
        add(valueLabel, "growx");
    }

    public void setValue(String value) {
        valueLabel.setText(value != null ? value : "0");
        if (value == null) {
            valueLabel.setFont(AppTheme.titleFont(21));
            return;
        }

        int len = value.length();
        if (len > 18) {
            valueLabel.setFont(AppTheme.titleFont(13));
        } else if (len > 14) {
            valueLabel.setFont(AppTheme.titleFont(15));
        } else if (len > 10) {
            valueLabel.setFont(AppTheme.titleFont(18));
        } else {
            valueLabel.setFont(AppTheme.titleFont(21));
        }
    }
}
