package com.restaurant.pos.ui.admin;

import com.restaurant.pos.AppContext;
import com.restaurant.pos.model.Money;
import com.restaurant.pos.model.Order;
import com.restaurant.pos.model.OrderStatus;
import com.restaurant.pos.model.OrderType;
import com.restaurant.pos.model.User;
import com.restaurant.pos.service.SalesReport;
import com.restaurant.pos.service.TopSellingItem;
import com.restaurant.pos.ui.components.EmptyStateTable;
import com.restaurant.pos.ui.components.SquirclePanel;
import com.restaurant.pos.ui.format.DisplayLabels;
import com.restaurant.pos.ui.theme.AppTheme;
import com.restaurant.pos.ui.theme.Icons;
import com.restaurant.pos.ui.theme.Squircle;
import com.restaurant.pos.util.MoneyFormatter;
import net.miginfocom.swing.MigLayout;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.SwingConstants;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.TableCellRenderer;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Graphics;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;

public final class DashboardPanel extends JPanel {

    private static final DateTimeFormatter DATE_FORMATTER =
            DateTimeFormatter.ofPattern("EEEE, MMMM d, yyyy").withZone(ZoneId.systemDefault());
    private static final DateTimeFormatter ORDER_TIME_FORMAT =
            DateTimeFormatter.ofPattern("MM/dd HH:mm").withZone(ZoneId.systemDefault());

    private final AppContext context;

    private final JLabel dateLabel = new JLabel();
    private final JButton refreshButton = new JButton("Refresh");
    private final Metric grossSales = new Metric("Gross sales");
    private final Metric netRevenue = new Metric("Net revenue");
    private final Metric completedOrders = new Metric("Completed orders");
    private final Metric averageOrder = new Metric("Average order");

    private final DailySalesChart salesChart = new DailySalesChart();
    private DailySalesChart.ChartMode activeChartMode = DailySalesChart.ChartMode.DAILY;
    private final JButton btnDaily   = new JButton("Daily");
    private final JButton btnWeekly  = new JButton("Weekly");
    private final JButton btnMonthly = new JButton("Monthly");

    private final RecentOrdersTableModel recentOrdersModel = new RecentOrdersTableModel();
    private final TopSellingTableModel topSellingModel = new TopSellingTableModel();

    private final JLabel summaryItemsVal = new JLabel("0");
    private final JLabel summaryVatVal       = new JLabel(MoneyFormatter.format(Money.ZERO));
    private final JLabel summaryDiscountVal  = new JLabel(MoneyFormatter.format(Money.ZERO));
    private final JLabel summaryVoidVal      = new JLabel("0");
    private final JLabel summaryAvgItemsVal  = new JLabel("0.0");
    private final JLabel summaryChannelVal   = new JLabel("0 / 0");

    public DashboardPanel(AppContext context, User currentUser) {
        super(new MigLayout("insets 18 20 18 20, fill", "[grow,fill]", "[][][grow,fill]"));
        this.context = context;

        setBackground(AppTheme.BACKGROUND);

        add(buildHeader(), "growx, wrap, gapbottom 12");
        add(buildMetricsStrip(), "growx, wrap, gapbottom 12");
        add(buildOverview(), "grow");

        refresh();
        addComponentListener(new java.awt.event.ComponentAdapter() {
            @Override
            public void componentShown(java.awt.event.ComponentEvent e) {
                refresh();
            }
        });
    }

    public DashboardPanel(AppContext context) {
        this(context, null);
    }

    private JPanel buildHeader() {
        JPanel header = new JPanel(new MigLayout("insets 0, fillx", "[grow][]"));
        header.setOpaque(false);

        JPanel titleBox = new JPanel(new MigLayout("insets 0, wrap 1, gapy 2"));
        titleBox.setOpaque(false);

        JLabel title = new JLabel("Sales today");
        title.setFont(AppTheme.titleFont(AppTheme.FONT_SIZE_DASHBOARD_TITLE));
        title.setForeground(AppTheme.TEXT_PRIMARY);

        dateLabel.setFont(AppTheme.captionFont());
        dateLabel.setForeground(AppTheme.TEXT_SECONDARY);
        titleBox.add(title, "growx");
        titleBox.add(dateLabel, "growx");
        header.add(titleBox, "growx");

        refreshButton.setFont(AppTheme.boldBodyFont());
        refreshButton.setIcon(Icons.refresh(AppTheme.TEXT_SECONDARY, 14));
        refreshButton.setIconTextGap(7);
        refreshButton.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        refreshButton.addActionListener(e -> refresh());
        header.add(refreshButton, "h 34!, align right");
        return header;
    }

    private JPanel buildMetricsStrip() {
        JPanel strip = new SquirclePanel(new MigLayout(
                "insets 10 16, fillx, gapx 15",
                "[grow,fill,sg metric]1[grow,fill,sg metric]1[grow,fill,sg metric]1[grow,fill,sg metric]"));
        List<Metric> metrics = List.of(grossSales, netRevenue, completedOrders, averageOrder);
        for (int i = 0; i < metrics.size(); i++) {
            if (i > 0) {
                metrics.get(i).setBorder(BorderFactory.createCompoundBorder(
                        BorderFactory.createMatteBorder(0, 1, 0, 0, AppTheme.BORDER),
                        BorderFactory.createEmptyBorder(0, 14, 0, 0)));
            }
            strip.add(metrics.get(i), "growx");
        }
        return strip;
    }

    private JPanel buildOverview() {
        JPanel overview = new JPanel(new MigLayout(
                "insets 0, fill, wrap 2", "[grow 53,fill]14[grow 47,fill]", "[232::,grow,fill]14[236::,grow,fill]"));
        overview.setOpaque(false);
        overview.add(buildChartSection(), "grow");
        overview.add(buildRecentTransactionsSection(), "grow");
        overview.add(buildTopSellingSection(), "grow");
        overview.add(buildTodaysSummarySection(), "grow");
        return overview;
    }

    private JPanel buildChartSection() {
        JPanel panel = new SquirclePanel(new BorderLayout(0, 8));
        panel.setBackground(AppTheme.CARD);
        panel.setBorder(BorderFactory.createCompoundBorder(
                Squircle.border(AppTheme.BORDER, Squircle.PANEL_RADIUS),
                BorderFactory.createEmptyBorder(14, 16, 14, 16)));

        JPanel headerBar = new JPanel(new BorderLayout());
        headerBar.setOpaque(false);

        headerBar.add(sectionTitle("Sales trend"), BorderLayout.WEST);

        JPanel btnGroupPanel = new JPanel(new MigLayout("insets 0", "[]6[]6[]"));
        btnGroupPanel.setOpaque(false);

        stylePeriodButton(btnDaily, DailySalesChart.ChartMode.DAILY);
        stylePeriodButton(btnWeekly, DailySalesChart.ChartMode.WEEKLY);
        stylePeriodButton(btnMonthly, DailySalesChart.ChartMode.MONTHLY);

        btnGroupPanel.add(btnDaily, "h 26!");
        btnGroupPanel.add(btnWeekly, "h 26!");
        btnGroupPanel.add(btnMonthly, "h 26!");

        headerBar.add(btnGroupPanel, BorderLayout.EAST);
        panel.add(headerBar, BorderLayout.NORTH);

        panel.add(salesChart, BorderLayout.CENTER);
        return panel;
    }

    private void stylePeriodButton(JButton button, DailySalesChart.ChartMode mode) {
        button.setFont(AppTheme.titleFont(11));
        button.setFocusPainted(false);
        button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));

        updatePeriodButtonStyle(button, mode == activeChartMode);

        button.addActionListener(e -> {
            activeChartMode = mode;
            updatePeriodButtonStyle(btnDaily, activeChartMode == DailySalesChart.ChartMode.DAILY);
            updatePeriodButtonStyle(btnWeekly, activeChartMode == DailySalesChart.ChartMode.WEEKLY);
            updatePeriodButtonStyle(btnMonthly, activeChartMode == DailySalesChart.ChartMode.MONTHLY);
            loadChartData();
        });
    }

    private void updatePeriodButtonStyle(JButton button, boolean active) {
        if (active) {
            button.setBackground(AppTheme.PRIMARY);
            button.setForeground(Color.WHITE);
            button.setBorder(BorderFactory.createEmptyBorder(4, 12, 4, 12));
        } else {
            button.setBackground(AppTheme.CARD);
            button.setForeground(AppTheme.TEXT_SECONDARY);
            button.setBorder(BorderFactory.createEmptyBorder(4, 12, 4, 12));
        }
    }

    private JPanel buildRecentTransactionsSection() {
        JPanel panel = new SquirclePanel(new BorderLayout(0, 8));
        panel.setBackground(AppTheme.CARD);
        panel.setBorder(BorderFactory.createCompoundBorder(
                Squircle.border(AppTheme.BORDER, Squircle.PANEL_RADIUS),
                BorderFactory.createEmptyBorder(14, 16, 14, 16)));

        JPanel header = new JPanel(new BorderLayout());
        header.setOpaque(false);

        header.add(sectionTitle("Recent orders"), BorderLayout.WEST);
        panel.add(header, BorderLayout.NORTH);

        JTable table = dashboardTable(recentOrdersModel, "No recent orders.",
                SwingConstants.LEFT, SwingConstants.LEFT, SwingConstants.LEFT, SwingConstants.LEFT,
                SwingConstants.RIGHT, SwingConstants.CENTER);
        table.getColumnModel().getColumn(5).setCellRenderer(new StatusRenderer());

        table.getColumnModel().getColumn(0).setPreferredWidth(70);
        table.getColumnModel().getColumn(1).setPreferredWidth(82);
        table.getColumnModel().getColumn(2).setPreferredWidth(90);
        table.getColumnModel().getColumn(3).setPreferredWidth(70);
        table.getColumnModel().getColumn(4).setPreferredWidth(82);
        table.getColumnModel().getColumn(5).setPreferredWidth(80);

        panel.add(tableScrollPane(table), BorderLayout.CENTER);

        return panel;
    }

    private JPanel buildTopSellingSection() {
        JPanel panel = new SquirclePanel(new BorderLayout(0, 8));
        panel.setBackground(AppTheme.CARD);
        panel.setBorder(BorderFactory.createCompoundBorder(
                Squircle.border(AppTheme.BORDER, Squircle.PANEL_RADIUS),
                BorderFactory.createEmptyBorder(14, 16, 14, 16)));

        JPanel header = new JPanel(new BorderLayout());
        header.setOpaque(false);

        header.add(sectionTitle("Top selling items"), BorderLayout.WEST);
        panel.add(header, BorderLayout.NORTH);

        JTable table = dashboardTable(topSellingModel, "Items appear here after the first sale.",
                SwingConstants.LEFT, SwingConstants.RIGHT, SwingConstants.RIGHT);
        table.getColumnModel().getColumn(0).setPreferredWidth(155);
        table.getColumnModel().getColumn(1).setPreferredWidth(46);
        table.getColumnModel().getColumn(2).setPreferredWidth(85);
        panel.add(tableScrollPane(table), BorderLayout.CENTER);
        return panel;
    }

    private JPanel buildTodaysSummarySection() {
        JPanel panel = new SquirclePanel(new BorderLayout(0, 8));
        panel.setBorder(BorderFactory.createCompoundBorder(
                Squircle.border(AppTheme.BORDER, Squircle.PANEL_RADIUS),
                BorderFactory.createEmptyBorder(14, 16, 14, 16)));
        panel.add(sectionTitle("Today's summary"), BorderLayout.NORTH);

        JPanel rows = new JPanel(new MigLayout("insets 0, fillx, wrap 1, gapy 0", "[grow,fill]"));
        rows.setOpaque(false);
        rows.add(summaryRow("VAT collected", summaryVatVal));
        rows.add(summaryRow("Discounts", summaryDiscountVal));
        rows.add(summaryRow("Voided orders", summaryVoidVal));
        rows.add(summaryRow("Items sold", summaryItemsVal));
        rows.add(summaryRow("Items per order", summaryAvgItemsVal));
        rows.add(summaryRow("Dine-in / takeout", summaryChannelVal));
        panel.add(rows, BorderLayout.CENTER);
        return panel;
    }

    private static JPanel summaryRow(String text, JLabel value) {
        JPanel row = new JPanel(new MigLayout("insets 0, fillx", "[grow,fill][right]"));
        row.setOpaque(false);
        row.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, AppTheme.BORDER_SUBTLE),
                BorderFactory.createEmptyBorder(5, 0, 5, 3)));
        JLabel label = new JLabel(text);
        label.setForeground(AppTheme.TEXT_SECONDARY);
        value.setFont(AppTheme.boldBodyFont());
        value.setForeground(AppTheme.TEXT_PRIMARY);
        value.setHorizontalAlignment(SwingConstants.RIGHT);
        value.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, 4));
        row.add(label);
        row.add(value, "growx, wmin 110");
        return row;
    }

    private static JLabel sectionTitle(String text) {
        JLabel title = new JLabel(text);
        title.setFont(AppTheme.sectionFont(AppTheme.FONT_SIZE_SECTION_HEADER));
        title.setForeground(AppTheme.TEXT_PRIMARY);
        return title;
    }

    private static JTable dashboardTable(AbstractTableModel model, String emptyMessage, int... alignments) {
        JTable table = new EmptyStateTable(model, emptyMessage);
        table.setFont(AppTheme.bodyFont());
        table.setRowHeight(31);
        table.setIntercellSpacing(new Dimension(0, 1));
        table.setShowGrid(false);
        table.setShowHorizontalLines(true);
        table.setGridColor(AppTheme.BORDER_SUBTLE);
        table.setBackground(AppTheme.CARD);
        for (int column = 0; column < alignments.length; column++) {
            DefaultTableCellRenderer renderer = new DefaultTableCellRenderer();
            renderer.setHorizontalAlignment(alignments[column]);
            renderer.setBorder(BorderFactory.createEmptyBorder(0, 4, 0, 4));
            table.getColumnModel().getColumn(column).setCellRenderer(renderer);
        }
        var header = table.getTableHeader();
        header.setFont(AppTheme.boldBodyFont());
        header.setForeground(AppTheme.TEXT_SECONDARY);
        header.setPreferredSize(new Dimension(0, 31));
        header.setReorderingAllowed(false);
        TableCellRenderer delegate = header.getDefaultRenderer();
        header.setDefaultRenderer((source, value, selected, focused, row, column) -> {
            Component cell = delegate.getTableCellRendererComponent(source, value, selected, focused, row, column);
            if (cell instanceof JLabel label && column >= 0) {
                label.setHorizontalAlignment(alignments[column]);
                label.setBorder(BorderFactory.createCompoundBorder(
                        BorderFactory.createMatteBorder(0, 0, 1, 0, AppTheme.BORDER),
                        BorderFactory.createEmptyBorder(0, 4, 0, 4)));
            }
            return cell;
        });
        return table;
    }

    private static JScrollPane tableScrollPane(JTable table) {
        JScrollPane scroll = new JScrollPane(table);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        return scroll;
    }

    public void refresh() {
        LocalDate today = LocalDate.now();
        ZoneId zone = ZoneId.systemDefault();
        Instant startOfToday = today.atStartOfDay(zone).toInstant();
        Instant now = Instant.now();
        Instant exclusiveEnd = now.plusMillis(1);

        SalesReport todayReport = context.reportService().salesReport(startOfToday, exclusiveEnd);

        LocalTime nowTime = LocalTime.now();
        LocalDate lastWeekDate = today.minusWeeks(1);
        Instant lastWeekStart = lastWeekDate.atStartOfDay(zone).toInstant();
        Instant lastWeekEnd = lastWeekDate.atTime(nowTime).atZone(zone).toInstant();
        SalesReport baselineReport = context.reportService().salesReport(lastWeekStart, lastWeekEnd);

        String dayName = lastWeekDate.getDayOfWeek().name();
        String baselineLabel = "vs last " + dayName.substring(0, 1).toUpperCase() + dayName.substring(1, 3).toLowerCase();

        if (baselineReport.orderCount() == 0) {
            LocalDate yesterdayDate = today.minusDays(1);
            Instant yesterdayStart = yesterdayDate.atStartOfDay(zone).toInstant();
            Instant yesterdayEnd = yesterdayDate.atTime(nowTime).atZone(zone).toInstant();
            SalesReport yesterdayReport = context.reportService().salesReport(yesterdayStart, yesterdayEnd);
            if (yesterdayReport.orderCount() > 0) {
                baselineReport = yesterdayReport;
                baselineLabel = "vs yesterday";
            }
        }

        dateLabel.setText(DATE_FORMATTER.format(now));
        Money average = todayReport.orderCount() > 0
                ? Money.ofMinorUnits(todayReport.grossRevenue().toMinorUnits() / todayReport.orderCount())
                : Money.ZERO;
        grossSales.setValue(MoneyFormatter.format(todayReport.grossRevenue()));
        netRevenue.setValue(MoneyFormatter.format(todayReport.netRevenue()));
        completedOrders.setValue(String.valueOf(todayReport.orderCount()));
        averageOrder.setValue(MoneyFormatter.format(average));
        summaryItemsVal.setText(String.valueOf(todayReport.itemsSold()));
        summaryItemsVal.getAccessibleContext().setAccessibleDescription("Items from completed orders today");

        boolean hasBaseline = baselineReport.orderCount() > 0;
        grossSales.setDetail(hasBaseline
                ? formatPctBadge(calcPctChange(todayReport.grossRevenue().toMinorUnits(),
                        baselineReport.grossRevenue().toMinorUnits())) + " " + baselineLabel
                : "Total charged on paid orders, including VAT");
        netRevenue.setDetail(hasBaseline
                ? formatPctBadge(calcPctChange(todayReport.netRevenue().toMinorUnits(),
                        baselineReport.netRevenue().toMinorUnits())) + " " + baselineLabel
                : "Revenue after VAT and discounts");
        completedOrders.setDetail(hasBaseline
                ? String.format("%+d orders %s", todayReport.orderCount() - baselineReport.orderCount(), baselineLabel)
                : "Paid orders today");
        long baselineAverage = hasBaseline ? baselineReport.grossRevenue().toMinorUnits() / baselineReport.orderCount() : 0;
        averageOrder.setDetail(hasBaseline
                ? formatPctBadge(calcPctChange(average.toMinorUnits(), baselineAverage)) + " " + baselineLabel
                : "Gross sales divided by completed orders");
        if (hasBaseline) {
            summaryItemsVal.getAccessibleContext().setAccessibleDescription(String.format("%+d items %s",
                    todayReport.itemsSold() - baselineReport.itemsSold(), baselineLabel));
        }

        topSellingModel.setItems(todayReport.topSellingItems());

        Instant thirtyDaysAgo = today.minusDays(30).atStartOfDay(zone).toInstant();
        List<Order> recentOrders = context.orderService().findOrderHistory(thirtyDaysAgo, exclusiveEnd);
        int orderLimit = Math.min(15, recentOrders.size());
        recentOrdersModel.setOrders(recentOrders.subList(0, orderLimit));

        summaryVatVal.setText(MoneyFormatter.format(todayReport.vatCollected()));

        List<Order> todayOrders = context.orderService().findOrderHistory(startOfToday, exclusiveEnd);
        Money todayDiscounts = Money.ZERO;
        long dineInCount = 0;
        long takeOutCount = 0;

        for (Order o : todayOrders) {
            if (o.status() == OrderStatus.PAID) {
                todayDiscounts = todayDiscounts.add(o.discountAmount());
                if (o.orderType() == OrderType.DINE_IN) dineInCount++;
                else if (o.orderType() == OrderType.TAKE_OUT) takeOutCount++;
            }
        }
        summaryDiscountVal.setText(MoneyFormatter.format(todayDiscounts));

        List<Order> voidedOrders = context.reportService().voidReport(startOfToday, exclusiveEnd);
        summaryVoidVal.setText(String.valueOf(voidedOrders.size()));

        double avgItems = todayReport.orderCount() > 0 ? (double) todayReport.itemsSold() / todayReport.orderCount() : 0.0;
        summaryAvgItemsVal.setText(String.format("%.1f", avgItems));

        summaryChannelVal.setText(dineInCount + " / " + takeOutCount);

        loadChartData();

        refreshButton.getAccessibleContext().setAccessibleDescription(
                "Last refreshed at " + LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm")));
    }

    private void loadChartData() {
        LocalDate today = LocalDate.now();
        ZoneId sysZone = ZoneId.systemDefault();
        List<DailySalesChart.DayTotal> chartData = new java.util.ArrayList<>();

        if (activeChartMode == DailySalesChart.ChartMode.DAILY) {
            DateTimeFormatter dayLabel = DateTimeFormatter.ofPattern("MM/dd");
            for (int i = 6; i >= 0; i--) {
                LocalDate day = today.minusDays(i);
                Instant from = day.atStartOfDay(sysZone).toInstant();
                Instant to   = day.plusDays(1).atStartOfDay(sysZone).toInstant();
                SalesReport dayReport = context.reportService().salesReport(from, to);
                chartData.add(new DailySalesChart.DayTotal(day.format(dayLabel), dayReport.grossRevenue()));
            }
        } else if (activeChartMode == DailySalesChart.ChartMode.WEEKLY) {
            DateTimeFormatter weekLabelFormatter = DateTimeFormatter.ofPattern("MM/dd");
            for (int i = 7; i >= 0; i--) {
                LocalDate weekStart = today.minusWeeks(i).with(java.time.temporal.TemporalAdjusters.previousOrSame(java.time.DayOfWeek.MONDAY));
                LocalDate weekEnd = weekStart.plusDays(7);
                Instant from = weekStart.atStartOfDay(sysZone).toInstant();
                Instant to   = weekEnd.atStartOfDay(sysZone).toInstant();
                SalesReport weekReport = context.reportService().salesReport(from, to);
                String label = weekStart.format(weekLabelFormatter);
                chartData.add(new DailySalesChart.DayTotal("W-" + label, weekReport.grossRevenue()));
            }
        } else if (activeChartMode == DailySalesChart.ChartMode.MONTHLY) {
            DateTimeFormatter monthLabelFormatter = DateTimeFormatter.ofPattern("MMM");
            for (int i = 5; i >= 0; i--) {
                LocalDate monthStart = today.minusMonths(i).withDayOfMonth(1);
                LocalDate monthEnd = monthStart.plusMonths(1);
                Instant from = monthStart.atStartOfDay(sysZone).toInstant();
                Instant to   = monthEnd.atStartOfDay(sysZone).toInstant();
                SalesReport monthReport = context.reportService().salesReport(from, to);
                chartData.add(new DailySalesChart.DayTotal(monthStart.format(monthLabelFormatter), monthReport.grossRevenue()));
            }
        }

        salesChart.setData(activeChartMode, chartData);
    }

    private static double calcPctChange(long current, long previous) {
        if (previous == 0) {
            return current > 0 ? 100.0 : 0.0;
        }
        return ((double) (current - previous) / previous) * 100.0;
    }

    private static String formatPctBadge(double pct) {
        if (pct > 0) {
            return String.format("+%.1f%%", pct);
        } else if (pct < 0) {
            return String.format("%.1f%%", pct);
        } else {
            return "0.0%";
        }
    }

    private static final class Metric extends JPanel {
        private final JLabel label;
        private final JLabel value = new JLabel("0");

        Metric(String title) {
            super(new MigLayout("insets 0, fillx, wrap 1, gapy 2", "[grow,fill]"));
            setOpaque(false);
            label = new JLabel(title);
            label.setFont(AppTheme.captionFont());
            label.setForeground(AppTheme.TEXT_SECONDARY);
            value.setForeground(AppTheme.TEXT_PRIMARY);
            add(label, "growx");
            add(value, "growx");
        }

        void setValue(String text) {
            value.setFont(AppTheme.titleFont(text.length() > 13 ? 19 : 24));
            value.setText(text);
        }

        void setDetail(String detail) {
            value.getAccessibleContext().setAccessibleDescription(detail);
        }
    }

    private static final class TopSellingTableModel extends AbstractTableModel {
        private static final String[] COLUMNS = {"Item", "Sold", "Sales"};
        private List<TopSellingItem> items = List.of();

        void setItems(List<TopSellingItem> items) { this.items = items; fireTableDataChanged(); }

        @Override public int getRowCount()    { return items.size(); }
        @Override public int getColumnCount() { return COLUMNS.length; }
        @Override public String getColumnName(int col) { return COLUMNS[col]; }

        @Override
        public Object getValueAt(int row, int col) {
            TopSellingItem item = items.get(row);
            return switch (col) {
                case 0 -> item.itemName();
                case 1 -> item.quantitySold();
                case 2 -> MoneyFormatter.format(item.revenue());
                default -> "";
            };
        }
    }

    private static final class RecentOrdersTableModel extends AbstractTableModel {
        private static final String[] COLUMNS = {"Order #", "Time", "Cashier", "Type", "Total", "Status"};
        private List<Order> orders = List.of();

        void setOrders(List<Order> orders) { this.orders = orders; fireTableDataChanged(); }

        @Override public int getRowCount()    { return orders.size(); }
        @Override public int getColumnCount() { return COLUMNS.length; }
        @Override public String getColumnName(int col) { return COLUMNS[col]; }

        @Override
        public Object getValueAt(int row, int col) {
            Order o = orders.get(row);
            return switch (col) {
                case 0 -> o.orderNumber();
                case 1 -> ORDER_TIME_FORMAT.format(o.placedAt());
                case 2 -> o.cashierName();
                case 3 -> DisplayLabels.orderType(o.orderType());
                case 4 -> MoneyFormatter.format(o.totalDue());
                case 5 -> o.status();
                default -> "";
            };
        }
    }

    private static final class StatusRenderer extends DefaultTableCellRenderer {
        private Color chip = AppTheme.BORDER_SUBTLE;

        @Override
        public Component getTableCellRendererComponent(JTable table, Object value,
                                                       boolean selected, boolean focused, int row, int column) {
            super.getTableCellRendererComponent(table, value, selected, focused, row, column);
            if (!(value instanceof OrderStatus status)) {
                setText(value != null ? value.toString() : "");
                setForeground(AppTheme.TEXT_PRIMARY);
                chip = AppTheme.BORDER_SUBTLE;
                setHorizontalAlignment(SwingConstants.CENTER);
                setFont(AppTheme.titleFont(11));
                setOpaque(false);
                return this;
            }
            setText(DisplayLabels.orderStatus(status));
            setForeground(switch (status) {
                case PAID -> AppTheme.SUCCESS;
                case VOIDED -> AppTheme.DANGER;
                case OPEN -> AppTheme.WARNING;
            });
            chip = switch (status) {
                case PAID -> AppTheme.SUCCESS_BG;
                case VOIDED -> AppTheme.DANGER_BG;
                case OPEN -> AppTheme.WARNING_BG;
            };
            setHorizontalAlignment(SwingConstants.CENTER);
            setFont(AppTheme.titleFont(11));
            setOpaque(false);
            return this;
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            graphics.setColor(getBackground());
            graphics.fillRect(0, 0, getWidth(), getHeight());
            int width = Math.min(getWidth() - 4, getFontMetrics(getFont()).stringWidth(getText()) + 16);
            int height = Math.min(getHeight() - 4, 20);
            Squircle.fill(graphics, (getWidth() - width) / 2, (getHeight() - height) / 2,
                    width, height, 7, chip);
            super.paintComponent(graphics);
        }
    }

}
