package com.restaurant.pos.ui.order;

import com.restaurant.pos.AppContext;
import com.restaurant.pos.model.CheckoutResult;
import com.restaurant.pos.model.Order;
import com.restaurant.pos.model.OrderStatus;
import com.restaurant.pos.model.Payment;
import com.restaurant.pos.model.Role;
import com.restaurant.pos.model.User;
import com.restaurant.pos.ui.components.DatePickerButton;
import com.restaurant.pos.ui.components.EmptyStateTable;
import com.restaurant.pos.ui.components.InputFilters;
import com.restaurant.pos.ui.components.SquirclePanel;
import com.restaurant.pos.ui.components.StripedTableCellRenderer;
import com.restaurant.pos.ui.format.DisplayLabels;
import com.restaurant.pos.ui.theme.AppTheme;
import com.restaurant.pos.ui.theme.Icons;
import com.restaurant.pos.ui.theme.Squircle;
import com.restaurant.pos.util.MoneyFormatter;
import net.miginfocom.swing.MigLayout;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.ListSelectionModel;
import javax.swing.SwingUtilities;
import javax.swing.table.AbstractTableModel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Frame;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public final class OrderHistoryPanel extends JPanel {

    private static final int BUTTON_HEIGHT = 38;
    private static final int INPUT_HEIGHT = 36;
    private static final int ROW_HEIGHT = 38;
    private static final DateTimeFormatter TIME_FORMAT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm").withZone(ZoneId.systemDefault());

    private final AppContext context;
    private final User currentUser;
    private final OrderTableModel tableModel = new OrderTableModel();
    private final DatePickerButton fromPicker = new DatePickerButton(LocalDate.now());
    private final DatePickerButton toPicker   = new DatePickerButton(LocalDate.now());
    private final JTable orderTable;
    private JButton voidBtn;
    private JButton reprintBtn;

    public OrderHistoryPanel(AppContext context) {
        this(context, null);
    }

    public OrderHistoryPanel(AppContext context, User currentUser) {
        super(new BorderLayout(0, 16));
        this.context = context;
        this.currentUser = currentUser;

        setBackground(AppTheme.BACKGROUND);
        setBorder(BorderFactory.createEmptyBorder(20, 20, 20, 20));

        add(buildHeaderSection(), BorderLayout.NORTH);

        JPanel tableCard = new SquirclePanel(new BorderLayout(0, 12));
        tableCard.setBackground(AppTheme.CARD);
        tableCard.setBorder(BorderFactory.createCompoundBorder(
                Squircle.border(AppTheme.BORDER, Squircle.PANEL_RADIUS),
                BorderFactory.createEmptyBorder(16, 18, 16, 18)));

        orderTable = new EmptyStateTable(tableModel, "No orders in this date range.");
        orderTable.setRowHeight(ROW_HEIGHT);
        orderTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        orderTable.getTableHeader().setFont(AppTheme.titleFont(AppTheme.FONT_SIZE_TABLE_HEADER));
        orderTable.setFont(AppTheme.bodyFont());
        StripedTableCellRenderer.apply(orderTable);
        orderTable.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                updateActionStates();
            }
        });

        orderTable.getColumnModel().getColumn(0).setPreferredWidth(80);
        orderTable.getColumnModel().getColumn(1).setPreferredWidth(150);
        orderTable.getColumnModel().getColumn(2).setPreferredWidth(140);
        orderTable.getColumnModel().getColumn(3).setPreferredWidth(110);
        orderTable.getColumnModel().getColumn(4).setPreferredWidth(80);

        JScrollPane scrollPane = new JScrollPane(orderTable);
        scrollPane.setBorder(BorderFactory.createLineBorder(AppTheme.BORDER));
        tableCard.add(scrollPane, BorderLayout.CENTER);
        tableCard.add(buildActionBar(), BorderLayout.SOUTH);

        add(tableCard, BorderLayout.CENTER);

        loadToday();
        addComponentListener(new java.awt.event.ComponentAdapter() {
            @Override
            public void componentShown(java.awt.event.ComponentEvent e) {
                loadByDateRange(false);
            }
        });
    }

    private JPanel buildHeaderSection() {
        JPanel header = new JPanel(new MigLayout("insets 0, fillx, wrap 1", "[grow, fill]", "[]12[]"));
        header.setOpaque(false);

        JPanel titleBox = new JPanel(new MigLayout("insets 0, wrap 1, gapy 2"));
        titleBox.setOpaque(false);

        JLabel title = new JLabel("Order history");
        title.setFont(AppTheme.titleFont(AppTheme.FONT_SIZE_PAGE_TITLE));
        title.setForeground(AppTheme.TEXT_PRIMARY);

        String subtitleText = currentUser != null && currentUser.role() == Role.ADMINISTRATOR
                ? "View past orders, reprint receipts, or void orders"
                : "View past orders and reprint receipts";
        JLabel subtitle = new JLabel(subtitleText);
        subtitle.setFont(AppTheme.captionFont());
        subtitle.setForeground(AppTheme.TEXT_SECONDARY);

        titleBox.add(title);
        titleBox.add(subtitle);
        header.add(titleBox, "growx");

        JPanel filterBar = new SquirclePanel(new MigLayout("insets 12 16 12 16, fillx", "[]8[]16[]8[]16[]push"));
        filterBar.setBackground(AppTheme.CARD);
        filterBar.setBorder(BorderFactory.createCompoundBorder(
                Squircle.border(AppTheme.BORDER, Squircle.PANEL_RADIUS),
                BorderFactory.createEmptyBorder(0, 0, 0, 0)));

        JLabel fromLabel = new JLabel("From");
        fromLabel.setFont(AppTheme.bodyFont());
        fromLabel.setForeground(AppTheme.TEXT_SECONDARY);
        filterBar.add(fromLabel);
        filterBar.add(fromPicker, "w 165!, h " + INPUT_HEIGHT + "!");

        JLabel toLabel = new JLabel("To");
        toLabel.setFont(AppTheme.bodyFont());
        toLabel.setForeground(AppTheme.TEXT_SECONDARY);
        filterBar.add(toLabel);
        filterBar.add(toPicker, "w 165!, h " + INPUT_HEIGHT + "!");

        JButton searchBtn = new JButton("Search");
        searchBtn.setFont(AppTheme.titleFont(AppTheme.FONT_SIZE_BODY));
        searchBtn.setIcon(Icons.search(Color.WHITE, 14));
        searchBtn.setIconTextGap(8);
        searchBtn.setBackground(AppTheme.PRIMARY);
        searchBtn.setForeground(Color.WHITE);
        searchBtn.setFocusPainted(false);
        searchBtn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        searchBtn.setBorder(BorderFactory.createEmptyBorder(8, 18, 8, 18));
        searchBtn.addActionListener(e -> loadByDateRange());
        filterBar.add(searchBtn, "h " + BUTTON_HEIGHT + "!");

        header.add(filterBar, "growx");
        return header;
    }

    private JPanel buildActionBar() {
        JPanel bar = new JPanel(new MigLayout("insets 0", "push[]10[]"));
        bar.setOpaque(false);

        if (currentUser != null && currentUser.role() == Role.ADMINISTRATOR) {
            voidBtn = new JButton("Void order");
            voidBtn.setFont(AppTheme.titleFont(AppTheme.FONT_SIZE_BODY));
            voidBtn.setIcon(Icons.xCircle(AppTheme.DANGER, 14));
            voidBtn.setIconTextGap(8);
            voidBtn.setBackground(AppTheme.DANGER_BG);
            voidBtn.setForeground(AppTheme.DANGER);
            voidBtn.setBorder(BorderFactory.createEmptyBorder(7, 16, 7, 16));
            voidBtn.setFocusPainted(false);
            voidBtn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            voidBtn.addActionListener(e -> voidSelectedOrder());
            bar.add(voidBtn, "h " + BUTTON_HEIGHT + "!");
        }

        reprintBtn = new JButton("Reprint receipt");
        reprintBtn.setFont(AppTheme.titleFont(AppTheme.FONT_SIZE_BODY));
        reprintBtn.setIcon(Icons.printer(Color.WHITE, 14));
        reprintBtn.setIconTextGap(8);
        reprintBtn.setBackground(AppTheme.PRIMARY);
        reprintBtn.setForeground(Color.WHITE);
        reprintBtn.setFocusPainted(false);
        reprintBtn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        reprintBtn.setBorder(BorderFactory.createEmptyBorder(8, 18, 8, 18));
        reprintBtn.addActionListener(e -> reprintSelected());
        bar.add(reprintBtn, "h " + BUTTON_HEIGHT + "!");

        return bar;
    }

    private void loadToday() {
        LocalDate today = LocalDate.now();
        Instant from = today.atStartOfDay(ZoneId.systemDefault()).toInstant();
        Instant to = today.plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant();
        tableModel.setOrders(fetchOrders(from, to));
        updateActionStates();
    }

    private void loadByDateRange() {
        loadByDateRange(true);
    }

    private void loadByDateRange(boolean showModalErrors) {
        LocalDate fromDate = fromPicker.getSelectedDate();
        LocalDate toDate   = toPicker.getSelectedDate();
        if (fromDate.isAfter(toDate)) {
            if (showModalErrors) {
                JOptionPane.showMessageDialog(this, "The start date must be on or before the end date.",
                        "Invalid date range", JOptionPane.WARNING_MESSAGE);
            }
            return;
        }
        Instant from = fromDate.atStartOfDay(ZoneId.systemDefault()).toInstant();
        Instant to   = toDate.plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant();
        tableModel.setOrders(fetchOrders(from, to));
        updateActionStates();
    }

    public void refresh() {
        loadByDateRange(false);
    }

    private void updateActionStates() {
        int row = orderTable.getSelectedRow();
        Order selected = row >= 0 && row < tableModel.getRowCount() ? tableModel.getOrderAt(row) : null;
        if (reprintBtn != null) {
            reprintBtn.setEnabled(selected != null && selected.status() != OrderStatus.OPEN);
        }
        if (voidBtn != null) {
            voidBtn.setEnabled(selected != null && selected.status() == OrderStatus.PAID);
        }
    }

    private List<Order> fetchOrders(Instant from, Instant to) {
        if (currentUser != null && currentUser.role() == Role.CASHIER && currentUser.id() != null) {
            return context.orderService().findOrderHistoryForCashier(currentUser.id(), from, to);
        }
        return context.orderService().findOrderHistory(from, to);
    }

    private void reprintSelected() {
        int row = orderTable.getSelectedRow();
        if (row < 0) {
            JOptionPane.showMessageDialog(this, "Select an order to reprint its receipt.",
                    "Select an order", JOptionPane.INFORMATION_MESSAGE);
            return;
        }

        Order order = tableModel.getOrderAt(row);
        Optional<Order> fullOrder = context.orderService().findOrderById(order.id());
        Optional<Payment> payment = context.orderService().findPaymentForOrder(order.id());

        if (fullOrder.isEmpty() || payment.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Could not open this receipt. Try selecting the order again.",
                    "Error", JOptionPane.ERROR_MESSAGE);
            return;
        }

        Frame owner = (Frame) SwingUtilities.getWindowAncestor(this);
        CheckoutResult result = new CheckoutResult(fullOrder.get(), payment.get());
        new ReceiptDialog(owner, context, result).setVisible(true);
    }

    private void voidSelectedOrder() {
        int row = orderTable.getSelectedRow();
        if (row < 0) {
            JOptionPane.showMessageDialog(this, "Select an order to void.",
                    "Select an order", JOptionPane.INFORMATION_MESSAGE);
            return;
        }

        Order order = tableModel.getOrderAt(row);
        if (order.status() == OrderStatus.VOIDED) {
            JOptionPane.showMessageDialog(this, "Order #" + order.orderNumber() + " is already voided.",
                    "Already voided", JOptionPane.WARNING_MESSAGE);
            return;
        }

        Frame owner = (Frame) SwingUtilities.getWindowAncestor(this);
        ConfirmVoidDialog dialog = new ConfirmVoidDialog(owner, context, currentUser, order.orderNumber());
        dialog.setVisible(true);

        String reason = dialog.getConfirmedReason();
        if (reason != null) {
            try {
                context.orderService().voidOrder(order.id(), currentUser.id(), currentUser.username(), reason);
                loadByDateRange();
                JOptionPane.showMessageDialog(this, "Order #" + order.orderNumber() + " has been voided.",
                        "Order voided", JOptionPane.INFORMATION_MESSAGE);
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(this,
                        "Could not void order: " + InputFilters.safeErrorMessage(ex, "Unexpected error."),
                        "Could not void order", JOptionPane.ERROR_MESSAGE);
            }
        }
    }

    private final class OrderTableModel extends AbstractTableModel {
        private static final String[] COLUMNS = {"Order #", "Date and time", "Cashier", "Total", "Status"};
        private List<Order> orders = new ArrayList<>();

        void setOrders(List<Order> orders) {
            this.orders = new ArrayList<>(orders);
            fireTableDataChanged();
        }

        Order getOrderAt(int row) {
            return orders.get(row);
        }

        @Override
        public int getRowCount() { return orders.size(); }

        @Override
        public int getColumnCount() { return COLUMNS.length; }

        @Override
        public String getColumnName(int column) { return COLUMNS[column]; }

        @Override
        public Object getValueAt(int rowIndex, int columnIndex) {
            Order o = orders.get(rowIndex);
            return switch (columnIndex) {
                case 0 -> o.orderNumber();
                case 1 -> TIME_FORMAT.format(o.placedAt());
                case 2 -> o.cashierName();
                case 3 -> MoneyFormatter.format(o.totalDue());
                case 4 -> DisplayLabels.orderStatus(o.status());
                default -> "";
            };
        }
    }
}
