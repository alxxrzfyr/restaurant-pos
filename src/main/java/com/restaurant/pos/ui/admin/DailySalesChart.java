package com.restaurant.pos.ui.admin;

import com.restaurant.pos.model.Money;
import com.restaurant.pos.ui.theme.AppTheme;
import com.restaurant.pos.ui.theme.Squircle;

import javax.swing.JComponent;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.util.List;
import java.util.Locale;

final class DailySalesChart extends JComponent {

    public enum ChartMode {
        DAILY,
        WEEKLY,
        MONTHLY
    }

    record DayTotal(String label, Money amount) {}

    private static final int LEFT_PAD   = 65;
    private static final int RIGHT_PAD  = 20;
    private static final int TOP_PAD    = 16;
    private static final int BOTTOM_PAD = 27;
    private static final int MAX_BAR_WIDTH = 38;
    private static final int GRID_LINES = 4;

    private static final Color BAR_SECONDARY = Color.decode("#99B2D7");
    private static final Color GRID_COLOR = AppTheme.BORDER_SUBTLE;
    private static final Color AXIS_COLOR = AppTheme.BORDER;

    private List<DayTotal> data = List.of();

    void setData(ChartMode mode, List<DayTotal> data) {
        this.data = data != null ? data : List.of();
        repaint();
    }

    @Override
    public Dimension getPreferredSize() {
        return new Dimension(500, 240);
    }

    @Override
    public Dimension getMinimumSize() {
        return new Dimension(280, 160);
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

        int width  = getWidth();
        int height = getHeight();

        g2.setColor(AppTheme.CARD);
        g2.fillRect(0, 0, width, height);

        int chartLeft   = LEFT_PAD;
        int chartRight  = width - RIGHT_PAD;
        int chartTop    = TOP_PAD;
        int chartBottom = height - BOTTOM_PAD;
        int chartH      = chartBottom - chartTop;
        int chartW      = chartRight - chartLeft;

        if (data.isEmpty() || data.stream().allMatch(day -> day.amount().isZero()) || chartH <= 10 || chartW <= 10) {
            drawEmptyState(g2, width, height);
            g2.dispose();
            return;
        }

        long maxMinor = data.stream().mapToLong(d -> d.amount().toMinorUnits()).max().orElse(100);
        if (maxMinor == 0) maxMinor = 100;
        maxMinor = calculateNiceMax(maxMinor);

        g2.setStroke(new BasicStroke(1f));
        for (int i = 0; i <= GRID_LINES; i++) {
            double fraction = (double) i / GRID_LINES;
            int y = (int) (chartBottom - chartH * fraction);

            g2.setColor(i == 0 ? AXIS_COLOR : GRID_COLOR);
            g2.drawLine(chartLeft, y, chartRight, y);

            long val = (long) (maxMinor * fraction);
            String label = formatAxisValue(val);
            g2.setColor(AppTheme.TEXT_SECONDARY);
            g2.setFont(AppTheme.mediumFont(11));
            FontMetrics fm = g2.getFontMetrics();
            g2.drawString(label, chartLeft - fm.stringWidth(label) - 8, y + fm.getAscent() / 2 - 2);
        }

        int barCount   = data.size();
        int slotWidth  = chartW / barCount;
        int barWidth   = Math.min(MAX_BAR_WIDTH, Math.max(16, slotWidth - 16));

        for (int i = 0; i < barCount; i++) {
            DayTotal day = data.get(i);
            int slotCenterX = chartLeft + (i * slotWidth) + (slotWidth / 2);
            int x = slotCenterX - (barWidth / 2);

            if (day.amount().isPositive()) {
                double ratio = (double) day.amount().toMinorUnits() / maxMinor;
                int barH = Math.max(4, (int) Math.round(chartH * ratio));
                int barY = chartBottom - barH;

                Color color = i == barCount - 1 ? AppTheme.ACCENT : BAR_SECONDARY;
                Squircle.fill(g2, x, barY, barWidth, barH, 5, color);
                if (barY > chartTop + 16) {
                    String label = formatAxisValue(day.amount().toMinorUnits());
                    g2.setFont(AppTheme.mediumFont(10));
                    FontMetrics metrics = g2.getFontMetrics();
                    g2.setColor(AppTheme.TEXT_SECONDARY);
                    g2.drawString(label, slotCenterX - metrics.stringWidth(label) / 2, barY - 5);
                }
            }

            g2.setColor(AppTheme.TEXT_SECONDARY);
            g2.setFont(AppTheme.mediumFont(10));
            FontMetrics fm = g2.getFontMetrics();
            String dayLabel = day.label();
            int labelX = x + (barWidth - fm.stringWidth(dayLabel)) / 2;
            g2.drawString(dayLabel, labelX, chartBottom + 16);
        }

        g2.dispose();
    }

    private static void drawEmptyState(Graphics2D g2, int width, int height) {
        g2.setColor(AppTheme.TEXT_SECONDARY);
        g2.setFont(AppTheme.mediumFont(13));
        String msg = "No sales data recorded for this period";
        FontMetrics fm = g2.getFontMetrics();
        g2.drawString(msg, (width - fm.stringWidth(msg)) / 2, height / 2);
    }

    private static long calculateNiceMax(long maxMinor) {
        if (maxMinor <= 100000) return Math.max(50000, ((maxMinor + 19999) / 20000) * 20000);
        if (maxMinor <= 1000000) return ((maxMinor + 199999) / 200000) * 200000;
        return ((maxMinor + 999999) / 1000000) * 1000000;
    }

    private static String formatAxisValue(long minorUnits) {
        if (minorUnits == 0) return "₱0";
        if (minorUnits < 100) return String.format(Locale.US, "₱%.2f", minorUnits / 100.0);
        long pesos = minorUnits / 100;
        if (pesos >= 1_000_000) return String.format(Locale.US, "₱%.1fM", pesos / 1_000_000.0);
        if (pesos >= 1_000) {
            return pesos % 1000 == 0
                    ? "₱" + (pesos / 1000) + "k"
                    : String.format(Locale.US, "₱%.1fk", pesos / 1000.0);
        }
        return "₱" + pesos;
    }

}
