package com.restaurant.pos.ui.order;

import com.restaurant.pos.AppContext;
import com.restaurant.pos.model.MenuItem;
import com.restaurant.pos.model.Order;
import com.restaurant.pos.model.Role;
import com.restaurant.pos.model.User;
import com.restaurant.pos.ui.components.InputFilters;
import com.restaurant.pos.ui.components.StripedTableCellRenderer;
import com.restaurant.pos.ui.format.DisplayLabels;
import com.restaurant.pos.ui.theme.AppTheme;
import com.restaurant.pos.ui.theme.Icons;
import com.restaurant.pos.util.MoneyFormatter;
import net.miginfocom.swing.MigLayout;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableModel;
import java.awt.Cursor;
import java.awt.Frame;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

public final class SearchDialog extends JDialog {

    private static final Logger log = LoggerFactory.getLogger(SearchDialog.class);
    private static final DateTimeFormatter TIMESTAMP_FORMAT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm").withZone(ZoneId.systemDefault());

    private final AppContext context;
    private final User currentUser;

    private final JTextField searchField = new JTextField();
    private final DefaultTableModel menuTableModel;
    private final JTable menuTable;
    private final DefaultTableModel orderTableModel;
    private final JTable orderTable;
    private final JButton reprintBtn = new JButton("View receipt");
    private final JLabel errorLabel = new JLabel(" ");

    private List<MenuItem> allMenuItems = new ArrayList<>();
    private List<Order> allOrders = new ArrayList<>();
    private List<Order> filteredOrders = new ArrayList<>();

    public SearchDialog(Frame owner, AppContext context, User currentUser) {
        super(owner, "Search menu and orders", true);
        this.context = context;
        this.currentUser = currentUser;

        menuTableModel = new DefaultTableModel(new String[]{"ID", "Name", "Category", "Price", "Availability"}, 0) {
            @Override
            public boolean isCellEditable(int row, int column) { return false; }
        };
        menuTable = new JTable(menuTableModel);

        orderTableModel = new DefaultTableModel(new String[]{"Order #", "Date and time", "Cashier", "Total", "Status"}, 0) {
            @Override
            public boolean isCellEditable(int row, int column) { return false; }
        };
        orderTable = new JTable(orderTableModel);

        InputFilters.maxLength(searchField, 100);

        setContentPane(buildContent());
        InputFilters.bindEscapeToDispose(this);
        pack();
        setLocationRelativeTo(owner);
        setResizable(false);

        loadData();
    }

    private JPanel buildContent() {
        JPanel panel = new JPanel(new MigLayout("insets 20, wrap 1, fill", "[640!]"));
        panel.setBackground(AppTheme.CARD);

        JPanel headerPanel = new JPanel(new MigLayout("insets 0", "[]10[grow]"));
        headerPanel.setOpaque(false);

        JLabel searchIcon = new JLabel(Icons.search(AppTheme.ACCENT, 20));
        headerPanel.add(searchIcon);

        searchField.setFont(AppTheme.titleFont(AppTheme.FONT_SIZE_PAGE_TITLE));
        searchField.setToolTipText("Search by item, category, or order number");
        searchField.getDocument().addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e) { filterData(); }
            @Override public void removeUpdate(DocumentEvent e) { filterData(); }
            @Override public void changedUpdate(DocumentEvent e) { filterData(); }
        });
        headerPanel.add(searchField, "growx, h 40!");

        panel.add(headerPanel, "growx, gapbottom 12");

        JTabbedPane tabbedPane = new JTabbedPane();
        tabbedPane.setFont(AppTheme.titleFont(AppTheme.FONT_SIZE_BODY));

        menuTable.setFont(AppTheme.bodyFont());
        menuTable.setRowHeight(32);
        menuTable.getTableHeader().setFont(AppTheme.titleFont(AppTheme.FONT_SIZE_TABLE_HEADER));
        menuTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        StripedTableCellRenderer.apply(menuTable);

        JScrollPane menuScroll = new JScrollPane(menuTable);
        menuScroll.setBorder(BorderFactory.createLineBorder(AppTheme.BORDER));
        tabbedPane.addTab("Menu items", Icons.menu(AppTheme.TEXT_SECONDARY, 14), menuScroll);

        orderTable.setFont(AppTheme.bodyFont());
        orderTable.setRowHeight(32);
        orderTable.getTableHeader().setFont(AppTheme.titleFont(AppTheme.FONT_SIZE_TABLE_HEADER));
        orderTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        StripedTableCellRenderer.apply(orderTable);
        orderTable.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                updateReprintButtonState();
            }
        });

        orderTable.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2 && orderTable.getSelectedRow() >= 0) {
                    openSelectedOrderReceipt();
                }
            }
        });
        JScrollPane orderScroll = new JScrollPane(orderTable);
        orderScroll.setBorder(BorderFactory.createLineBorder(AppTheme.BORDER));

        JPanel orderPanel = new JPanel(new MigLayout("insets 0, wrap 1, fill", "[grow, fill]"));
        orderPanel.setOpaque(false);
        orderPanel.add(orderScroll, "grow, push, h 340!");

        JPanel orderFooter = new JPanel(new MigLayout("insets 0, fillx", "[grow][]"));
        orderFooter.setOpaque(false);

        JLabel scopeLabel = new JLabel("Showing orders from the last 90 days");
        scopeLabel.setFont(AppTheme.captionFont());
        scopeLabel.setForeground(AppTheme.TEXT_MUTED);
        orderFooter.add(scopeLabel, "align left");

        reprintBtn.setFont(AppTheme.titleFont(AppTheme.FONT_SIZE_BODY));
        reprintBtn.setIcon(Icons.fileText(AppTheme.TEXT_PRIMARY, 14));
        reprintBtn.setIconTextGap(6);
        reprintBtn.setBackground(AppTheme.CARD);
        reprintBtn.setBorder(BorderFactory.createEmptyBorder(7, 14, 7, 14));
        reprintBtn.setFocusPainted(false);
        reprintBtn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        reprintBtn.setEnabled(false);
        reprintBtn.addActionListener(e -> openSelectedOrderReceipt());
        orderFooter.add(reprintBtn, "align right");
        orderPanel.add(orderFooter, "growx, gapy 8");

        tabbedPane.addTab("Orders (90 days)", Icons.orders(AppTheme.TEXT_SECONDARY, 14), orderPanel);
        tabbedPane.setToolTipTextAt(1, "Shows orders placed in the last 90 days");

        panel.add(tabbedPane, "grow, h 400!, gapbottom 8");

        JPanel bottomBar = new JPanel(new MigLayout("insets 0, fillx", "[grow][]"));
        bottomBar.setOpaque(false);

        errorLabel.setFont(AppTheme.captionFont());
        errorLabel.setForeground(AppTheme.DANGER);
        bottomBar.add(errorLabel, "growx");

        JButton closeBtn = new JButton("Close");
        closeBtn.setFont(AppTheme.bodyFont());
        closeBtn.setBackground(AppTheme.CARD);
        closeBtn.setBorder(BorderFactory.createEmptyBorder(7, 14, 7, 14));
        closeBtn.setFocusPainted(false);
        closeBtn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        closeBtn.addActionListener(e -> dispose());
        bottomBar.add(closeBtn, "align right, h 36!");
        panel.add(bottomBar, "growx");

        return panel;
    }

    private void loadData() {
        errorLabel.setText(" ");
        try {
            allMenuItems = context.menuService().findAll();
            Instant now = Instant.now();
            Instant ninetyDaysAgo = now.minus(90, ChronoUnit.DAYS);
            Instant exclusiveEnd = now.plusMillis(1);
            if (currentUser != null && currentUser.role() == Role.CASHIER) {
                allOrders = context.orderService().findOrderHistoryForCashier(
                        currentUser.id(), ninetyDaysAgo, exclusiveEnd);
            } else {
                allOrders = context.orderService().findOrderHistory(ninetyDaysAgo, exclusiveEnd);
            }
            filterData();
        } catch (Exception ex) {
            log.warn("Failed to load search dialog data", ex);
            errorLabel.setText("Could not load search results: " + InputFilters.safeErrorMessage(ex, "Unexpected error."));
            updateReprintButtonState();
        }
    }

    private void filterData() {
        String query = searchField.getText().trim().toLowerCase();

        menuTableModel.setRowCount(0);
        for (MenuItem item : allMenuItems) {
            String categoryName = item.categoryName() != null ? item.categoryName() : "";
            if (query.isEmpty() ||
                    item.name().toLowerCase().contains(query) ||
                    categoryName.toLowerCase().contains(query)) {
                menuTableModel.addRow(new Object[]{
                        item.id(),
                        item.name(),
                        categoryName,
                        MoneyFormatter.format(item.price()),
                        DisplayLabels.availability(item.available())
                });
            }
        }

        orderTableModel.setRowCount(0);
        filteredOrders = new ArrayList<>();
        for (Order order : allOrders) {
            String dateStr = TIMESTAMP_FORMAT.format(order.placedAt());
            if (query.isEmpty() ||
                    order.orderNumber().toLowerCase().contains(query) ||
                    order.cashierName().toLowerCase().contains(query) ||
                    dateStr.toLowerCase().contains(query)) {
                filteredOrders.add(order);
                orderTableModel.addRow(new Object[]{
                        order.orderNumber(),
                        dateStr,
                        order.cashierName(),
                        MoneyFormatter.format(order.totalDue()),
                        DisplayLabels.orderStatus(order.status())
                });
            }
        }
        updateReprintButtonState();
    }

    private void updateReprintButtonState() {
        int row = orderTable.getSelectedRow();
        reprintBtn.setEnabled(row >= 0 && row < filteredOrders.size());
    }

    private void openSelectedOrderReceipt() {
        int selectedRow = orderTable.getSelectedRow();
        if (selectedRow < 0 || selectedRow >= filteredOrders.size()) return;

        long orderId = filteredOrders.get(selectedRow).id();
        Order fullOrder = context.orderService().findOrderById(orderId).orElse(null);
        var payment = context.orderService().findPaymentForOrder(orderId).orElse(null);

        if (fullOrder != null && payment != null) {
            ReceiptDialog receiptDialog = new ReceiptDialog((Frame) getOwner(), context, fullOrder, payment);
            receiptDialog.setVisible(true);
        } else {
            JOptionPane.showMessageDialog(this,
                    "Could not load the receipt for this order.",
                    "Receipt unavailable", JOptionPane.WARNING_MESSAGE);
        }
    }
}
