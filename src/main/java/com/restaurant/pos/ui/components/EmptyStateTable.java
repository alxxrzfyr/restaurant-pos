package com.restaurant.pos.ui.components;

import com.restaurant.pos.ui.theme.AppTheme;

import java.awt.FontMetrics;
import java.awt.Graphics;
import javax.swing.JTable;
import javax.swing.table.TableModel;

public final class EmptyStateTable extends JTable {

    private final String emptyMessage;

    public EmptyStateTable(TableModel model, String emptyMessage) {
        super(model);
        this.emptyMessage = emptyMessage;
        setFillsViewportHeight(true);
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        if (getRowCount() != 0) {
            return;
        }

        Graphics text = graphics.create();
        text.setColor(AppTheme.TEXT_SECONDARY);
        text.setFont(AppTheme.bodyFont());
        FontMetrics metrics = text.getFontMetrics();
        int x = Math.max(8, (getWidth() - metrics.stringWidth(emptyMessage)) / 2);
        int y = Math.max(metrics.getAscent() + 4, (getHeight() + metrics.getAscent() - metrics.getDescent()) / 2);
        text.drawString(emptyMessage, x, y);
        text.dispose();
    }
}
