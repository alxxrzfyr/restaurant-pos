package com.restaurant.pos.ui.admin;

import com.restaurant.pos.AppContext;
import com.restaurant.pos.exception.CategoryInUseException;
import com.restaurant.pos.model.Category;
import com.restaurant.pos.model.MenuItem;
import com.restaurant.pos.model.User;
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
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.DefaultTableCellRenderer;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Frame;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public final class MenuManagementPanel extends JPanel {

    private static final int ROW_HEIGHT = 38;

    private final AppContext context;
    private final User currentUser;

    private final CategoryTableModel categoryTableModel = new CategoryTableModel();
    private final MenuItemTableModel menuItemTableModel = new MenuItemTableModel();

    private final JTable categoryTable = new JTable(categoryTableModel);
    private final JTable menuItemTable = new JTable(menuItemTableModel);

    private final JLabel catCountLabel = new JLabel();
    private final JLabel itemCountLabel = new JLabel();

    private JButton editCatBtn;
    private JButton delCatBtn;
    private JButton editItemBtn;
    private JButton availabilityBtn;

    private List<MenuItem> allMenuItems = new ArrayList<>();

    public MenuManagementPanel(AppContext context, User currentUser) {
        super(new BorderLayout(0, 16));
        this.context = context;
        this.currentUser = currentUser;

        setBackground(AppTheme.BACKGROUND);
        setBorder(BorderFactory.createEmptyBorder(20, 20, 20, 20));

        add(buildHeaderBar(), BorderLayout.NORTH);
        add(buildTablesPane(), BorderLayout.CENTER);

        loadData();
        addComponentListener(new java.awt.event.ComponentAdapter() {
            @Override
            public void componentShown(java.awt.event.ComponentEvent e) {
                loadData();
            }
        });
    }

    private JPanel buildHeaderBar() {
        JPanel header = new JPanel(new MigLayout("insets 0, fillx", "[grow][]"));
        header.setOpaque(false);

        JPanel titleBox = new JPanel(new MigLayout("insets 0, wrap 1, gapy 2"));
        titleBox.setOpaque(false);

        JLabel title = new JLabel("Menu");
        title.setFont(AppTheme.titleFont(AppTheme.FONT_SIZE_PAGE_TITLE));
        title.setForeground(AppTheme.TEXT_PRIMARY);

        JLabel subtitle = new JLabel("Edit items, prices, and what cashiers can sell");
        subtitle.setFont(AppTheme.captionFont());
        subtitle.setForeground(AppTheme.TEXT_SECONDARY);

        titleBox.add(title);
        titleBox.add(subtitle);
        header.add(titleBox, "growx");

        return header;
    }

    private JButton createButton(String text, javax.swing.Icon icon, boolean danger, boolean primary) {
        JButton button = new JButton(text);
        if (icon != null) {
            button.setIcon(icon);
            button.setIconTextGap(8);
        }
        button.setFont(AppTheme.titleFont(AppTheme.FONT_SIZE_BODY));
        button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        button.setFocusPainted(false);

        if (primary) {
            button.setBackground(AppTheme.PRIMARY);
            button.setForeground(Color.WHITE);
            button.setBorder(BorderFactory.createEmptyBorder(8, 16, 8, 16));
        } else if (danger) {
            button.setBackground(AppTheme.DANGER_BG);
            button.setForeground(AppTheme.DANGER);
            button.setBorder(BorderFactory.createEmptyBorder(7, 14, 7, 14));
        } else {
            button.setBackground(AppTheme.CARD);
            button.setForeground(AppTheme.TEXT_PRIMARY);
            button.setBorder(BorderFactory.createEmptyBorder(7, 14, 7, 14));
        }
        return button;
    }

    private JPanel buildTablesPane() {
        categoryTable.setRowHeight(ROW_HEIGHT);
        categoryTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        categoryTable.getTableHeader().setFont(AppTheme.titleFont(AppTheme.FONT_SIZE_TABLE_HEADER));
        categoryTable.setFont(AppTheme.bodyFont());
        StripedTableCellRenderer.apply(categoryTable);
        categoryTable.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                filterItemsBySelectedCategory();
                updateActionStates();
            }
        });

        categoryTable.getColumnModel().getColumn(0).setPreferredWidth(45);
        categoryTable.getColumnModel().getColumn(1).setPreferredWidth(160);
        categoryTable.getColumnModel().getColumn(2).setPreferredWidth(60);

        menuItemTable.setRowHeight(ROW_HEIGHT);
        menuItemTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        menuItemTable.getTableHeader().setFont(AppTheme.titleFont(AppTheme.FONT_SIZE_TABLE_HEADER));
        menuItemTable.setFont(AppTheme.bodyFont());
        StripedTableCellRenderer.apply(menuItemTable);
        menuItemTable.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                updateActionStates();
            }
        });

        menuItemTable.getColumnModel().getColumn(0).setPreferredWidth(50);
        menuItemTable.getColumnModel().getColumn(1).setPreferredWidth(200);
        menuItemTable.getColumnModel().getColumn(2).setPreferredWidth(120);
        menuItemTable.getColumnModel().getColumn(3).setPreferredWidth(90);
        menuItemTable.getColumnModel().getColumn(4).setPreferredWidth(90);
        menuItemTable.getColumnModel().getColumn(5).setPreferredWidth(120);

        menuItemTable.getColumnModel().getColumn(5).setCellRenderer(new RoundedPillAvailabilityRenderer());

        JPanel catPanel = new SquirclePanel(new BorderLayout(0, 12));
        catPanel.setBackground(AppTheme.CARD);
        catPanel.setBorder(BorderFactory.createCompoundBorder(
                Squircle.border(AppTheme.BORDER, Squircle.PANEL_RADIUS),
                BorderFactory.createEmptyBorder(16, 16, 16, 16)));

        JPanel catHeader = new JPanel(new MigLayout("insets 0, fillx, wrap 1", "[grow, fill]", "[]8[]"));
        catHeader.setOpaque(false);

        JPanel catTitleRow = new JPanel(new MigLayout("insets 0, fillx", "[grow][]"));
        catTitleRow.setOpaque(false);
        JLabel catTitle = new JLabel("Categories");
        catTitle.setFont(AppTheme.titleFont(AppTheme.FONT_SIZE_SECTION_HEADER));
        catTitle.setForeground(AppTheme.TEXT_PRIMARY);
        catCountLabel.setFont(AppTheme.captionFont());
        catCountLabel.setForeground(AppTheme.TEXT_MUTED);
        catTitleRow.add(catTitle, "growx");
        catTitleRow.add(catCountLabel);
        catHeader.add(catTitleRow, "growx");

        JPanel catActions = new JPanel(new MigLayout("insets 0, fillx", "[grow]6[grow]6[grow]"));
        catActions.setOpaque(false);
        JButton addCatBtn = createButton("Add", Icons.plus(Color.WHITE, 14), false, true);
        addCatBtn.addActionListener(e -> onAddCategory());
        editCatBtn = createButton("Edit", Icons.edit(AppTheme.TEXT_PRIMARY, 14), false, false);
        editCatBtn.addActionListener(e -> onEditCategory());
        delCatBtn = createButton("Delete", Icons.trash(AppTheme.DANGER, 14), true, false);
        delCatBtn.addActionListener(e -> onDeleteCategory());

        catActions.add(addCatBtn, "growx, h 34!");
        catActions.add(editCatBtn, "growx, h 34!");
        catActions.add(delCatBtn, "growx, h 34!");
        catHeader.add(catActions, "growx");

        catPanel.add(catHeader, BorderLayout.NORTH);
        catPanel.add(new JScrollPane(categoryTable), BorderLayout.CENTER);

        JPanel itemPanel = new SquirclePanel(new BorderLayout(0, 12));
        itemPanel.setBackground(AppTheme.CARD);
        itemPanel.setBorder(BorderFactory.createCompoundBorder(
                Squircle.border(AppTheme.BORDER, Squircle.PANEL_RADIUS),
                BorderFactory.createEmptyBorder(16, 16, 16, 16)));

        JPanel itemHeader = new JPanel(new BorderLayout(8, 0));
        itemHeader.setOpaque(false);

        JPanel itemTitleBox = new JPanel(new MigLayout("insets 0, wrap 1, gapy 2"));
        itemTitleBox.setOpaque(false);
        JLabel itemTitle = new JLabel("Menu items");
        itemTitle.setFont(AppTheme.titleFont(AppTheme.FONT_SIZE_SECTION_HEADER));
        itemTitle.setForeground(AppTheme.TEXT_PRIMARY);
        itemCountLabel.setFont(AppTheme.captionFont());
        itemCountLabel.setForeground(AppTheme.TEXT_MUTED);
        itemTitleBox.add(itemTitle);
        itemTitleBox.add(itemCountLabel);
        itemHeader.add(itemTitleBox, BorderLayout.WEST);

        JPanel itemActions = new JPanel(new MigLayout("insets 0", "[]8[]8[]"));
        itemActions.setOpaque(false);
        JButton addItemBtn = createButton("Add item", Icons.plus(Color.WHITE, 14), false, true);
        addItemBtn.addActionListener(e -> onAddItem());
        editItemBtn = createButton("Edit item", Icons.edit(AppTheme.TEXT_PRIMARY, 14), false, false);
        editItemBtn.addActionListener(e -> onEditItem());
        availabilityBtn = createButton("Change availability", Icons.toggleOn(AppTheme.TEXT_PRIMARY, 14), false, false);
        availabilityBtn.addActionListener(e -> onToggleAvailability());

        itemActions.add(addItemBtn, "h 36!");
        itemActions.add(editItemBtn, "h 36!");
        itemActions.add(availabilityBtn, "h 36!");
        itemHeader.add(itemActions, BorderLayout.EAST);

        itemPanel.add(itemHeader, BorderLayout.NORTH);
        itemPanel.add(new JScrollPane(menuItemTable), BorderLayout.CENTER);

        JPanel tables = new JPanel(new MigLayout("insets 0, fill", "[360!,fill]12[grow,fill]", "[grow,fill]"));
        tables.setOpaque(false);
        tables.add(catPanel, "grow");
        tables.add(itemPanel, "grow");
        return tables;
    }

    public void refresh() {
        loadData();
    }

    private void loadData() {
        int prevCatRow = categoryTable.getSelectedRow();
        Long selectedCategoryId = prevCatRow >= 0 && prevCatRow < categoryTableModel.getRowCount()
                ? categoryTableModel.getCategoryAt(prevCatRow).id()
                : null;

        int prevItemRow = menuItemTable.getSelectedRow();
        Long selectedItemId = prevItemRow >= 0 && prevItemRow < menuItemTableModel.getRowCount()
                ? menuItemTableModel.getItemAt(prevItemRow).id()
                : null;

        List<Category> categories = context.categoryService().findAllOrdered();
        categoryTableModel.setCategories(categories);
        catCountLabel.setText(categories.size() + " configured");

        allMenuItems = context.menuService().findAll();

        if (selectedCategoryId != null) {
            for (int i = 0; i < categoryTableModel.getRowCount(); i++) {
                if (Objects.equals(categoryTableModel.getCategoryAt(i).id(), selectedCategoryId)) {
                    categoryTable.setRowSelectionInterval(i, i);
                    break;
                }
            }
        }

        filterItemsBySelectedCategory();

        if (selectedItemId != null) {
            for (int i = 0; i < menuItemTableModel.getRowCount(); i++) {
                if (Objects.equals(menuItemTableModel.getItemAt(i).id(), selectedItemId)) {
                    menuItemTable.setRowSelectionInterval(i, i);
                    break;
                }
            }
        }

        updateActionStates();
    }

    private void updateActionStates() {
        boolean catSelected = categoryTable.getSelectedRow() >= 0;
        editCatBtn.setEnabled(catSelected);
        delCatBtn.setEnabled(catSelected);

        boolean itemSelected = menuItemTable.getSelectedRow() >= 0;
        editItemBtn.setEnabled(itemSelected);
        availabilityBtn.setEnabled(itemSelected);
    }

    private void filterItemsBySelectedCategory() {
        int selectedRow = categoryTable.getSelectedRow();
        if (selectedRow >= 0 && selectedRow < categoryTableModel.getRowCount()) {
            Category cat = categoryTableModel.getCategoryAt(selectedRow);
            List<MenuItem> filtered = allMenuItems.stream()
                    .filter(item -> Objects.equals(item.categoryId(), cat.id()))
                    .toList();
            menuItemTableModel.setItems(filtered);
            itemCountLabel.setText("Showing " + filtered.size() + " items in " + cat.name());
        } else {
            menuItemTableModel.setItems(allMenuItems);
            itemCountLabel.setText("Showing all " + allMenuItems.size() + " items");
        }
    }

    private Frame getParentFrame() {
        return (Frame) SwingUtilities.getWindowAncestor(this);
    }

    private void onAddCategory() {
        CategoryDialog dialog = new CategoryDialog(getParentFrame(), context, currentUser, null);
        dialog.setVisible(true);
        if (dialog.isSaved()) {
            loadData();
        }
    }

    private void onEditCategory() {
        int selectedRow = categoryTable.getSelectedRow();
        if (selectedRow < 0) {
            JOptionPane.showMessageDialog(this, "Select a category to edit.", "Select a category", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        Category cat = categoryTableModel.getCategoryAt(selectedRow);
        CategoryDialog dialog = new CategoryDialog(getParentFrame(), context, currentUser, cat);
        dialog.setVisible(true);
        if (dialog.isSaved()) {
            loadData();
        }
    }

    private void onDeleteCategory() {
        int selectedRow = categoryTable.getSelectedRow();
        if (selectedRow < 0) {
            JOptionPane.showMessageDialog(this, "Select a category to delete.", "Select a category", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        Category cat = categoryTableModel.getCategoryAt(selectedRow);
        long itemCount = allMenuItems.stream()
                .filter(item -> Objects.equals(item.categoryId(), cat.id()))
                .count();
        if (itemCount > 0) {
            JOptionPane.showMessageDialog(this,
                    "Cannot delete category '" + cat.name() + "' because it still contains " + itemCount + " menu item(s).",
                    "Category in use", JOptionPane.WARNING_MESSAGE);
            return;
        }

        int choice = JOptionPane.showConfirmDialog(this,
                "Delete category '" + cat.name() + "'?\n" +
                "Categories that still contain menu items cannot be deleted.",
                "Delete category", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);

        if (choice == JOptionPane.YES_OPTION) {
            try {
                context.categoryService().delete(cat.id(), currentUser.id(), currentUser.username());
                loadData();
            } catch (CategoryInUseException ex) {
                JOptionPane.showMessageDialog(this,
                        InputFilters.safeErrorMessage(ex, "Category cannot be deleted while items are assigned to it."),
                        "Category in use", JOptionPane.WARNING_MESSAGE);
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(this,
                        "Could not delete category: " + InputFilters.safeErrorMessage(ex, "Unexpected error."),
                        "Error", JOptionPane.ERROR_MESSAGE);
            }
        }
    }

    private void onAddItem() {
        MenuItemDialog dialog = new MenuItemDialog(getParentFrame(), context, currentUser, null);
        dialog.setVisible(true);
        if (dialog.isSaved()) {
            loadData();
        }
    }

    private void onEditItem() {
        int selectedRow = menuItemTable.getSelectedRow();
        if (selectedRow < 0) {
            JOptionPane.showMessageDialog(this, "Select a menu item to edit.", "Select a menu item", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        MenuItem item = menuItemTableModel.getItemAt(selectedRow);
        MenuItemDialog dialog = new MenuItemDialog(getParentFrame(), context, currentUser, item);
        dialog.setVisible(true);
        if (dialog.isSaved()) {
            loadData();
        }
    }

    private void onToggleAvailability() {
        int selectedRow = menuItemTable.getSelectedRow();
        if (selectedRow < 0) {
            JOptionPane.showMessageDialog(this, "Select a menu item to change whether cashiers can sell it.",
                    "Select a menu item", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        MenuItem item = menuItemTableModel.getItemAt(selectedRow);
        boolean newState = !item.available();
        String action = newState ? "Make available" : "Make unavailable";
        String message = newState
                ? "Cashiers can sell " + item.name() + " again."
                : "Cashiers will no longer be able to add " + item.name() + " to new orders.";
        String[] choices = {action, "Cancel"};
        int choice = JOptionPane.showOptionDialog(this, message, "Change item availability",
                JOptionPane.DEFAULT_OPTION, JOptionPane.QUESTION_MESSAGE, null, choices, choices[1]);

        if (choice == 0) {
            try {
                context.menuService().setAvailability(item.id(), newState, currentUser.id(), currentUser.username());
                loadData();
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(this, "Could not update availability: " + ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
            }
        }
    }

    private static final class CategoryTableModel extends AbstractTableModel {
        private static final String[] COLUMNS = {"ID", "Category", "Position"};
        private List<Category> categories = new ArrayList<>();

        void setCategories(List<Category> categories) {
            this.categories = new ArrayList<>(categories);
            fireTableDataChanged();
        }

        Category getCategoryAt(int row) {
            return categories.get(row);
        }

        @Override
        public int getRowCount() {
            return categories.size();
        }

        @Override
        public int getColumnCount() {
            return COLUMNS.length;
        }

        @Override
        public String getColumnName(int column) {
            return COLUMNS[column];
        }

        @Override
        public Object getValueAt(int rowIndex, int columnIndex) {
            Category cat = categories.get(rowIndex);
            return switch (columnIndex) {
                case 0 -> cat.id();
                case 1 -> cat.name();
                case 2 -> cat.displayOrder();
                default -> "";
            };
        }
    }

    private static final class MenuItemTableModel extends AbstractTableModel {
        private static final String[] COLUMNS = {"ID", "Item", "Category", "Price", "Cost", "Availability"};
        private List<MenuItem> items = new ArrayList<>();

        void setItems(List<MenuItem> items) {
            this.items = new ArrayList<>(items);
            fireTableDataChanged();
        }

        MenuItem getItemAt(int row) {
            return items.get(row);
        }

        @Override
        public int getRowCount() {
            return items.size();
        }

        @Override
        public int getColumnCount() {
            return COLUMNS.length;
        }

        @Override
        public String getColumnName(int column) {
            return COLUMNS[column];
        }

        @Override
        public Object getValueAt(int rowIndex, int columnIndex) {
            MenuItem item = items.get(rowIndex);
            return switch (columnIndex) {
                case 0 -> item.id();
                case 1 -> item.name();
                case 2 -> item.categoryName() != null ? item.categoryName() : item.categoryId();
                case 3 -> MoneyFormatter.format(item.price());
                case 4 -> item.cost() != null ? MoneyFormatter.format(item.cost()) : "-";
                case 5 -> DisplayLabels.availability(item.available());
                default -> "";
            };
        }
    }

    private static final class RoundedPillAvailabilityRenderer extends DefaultTableCellRenderer {
        private String currentStatus = "";
        private boolean isRowSelected = false;

        @Override
        public Component getTableCellRendererComponent(JTable table, Object value,
                                                       boolean isSelected, boolean hasFocus,
                                                       int row, int column) {
            super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
            this.currentStatus = value != null ? value.toString() : "";
            this.isRowSelected = isSelected;
            setHorizontalAlignment(SwingConstants.CENTER);
            setFont(AppTheme.titleFont(11));
            setOpaque(false);

            if (currentStatus.startsWith("Available")) {
                setForeground(AppTheme.SUCCESS);
            } else {
                setForeground(AppTheme.DANGER);
            }
            return this;
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

            int w = getWidth();
            int h = getHeight();
            int pillW = 80;
            int pillH = 22;
            int x = (w - pillW) / 2;
            int y = (h - pillH) / 2;

            if (currentStatus.startsWith("Available")) {
                g2.setColor(isRowSelected ? Color.decode("#BBF7D0") : AppTheme.SUCCESS_BG);
                g2.fillRoundRect(x, y, pillW, pillH, 12, 12);
                g2.setColor(AppTheme.SUCCESS_BORDER);
                g2.drawRoundRect(x, y, pillW, pillH, 12, 12);
            } else {
                g2.setColor(isRowSelected ? Color.decode("#FECACA") : AppTheme.DANGER_BG);
                g2.fillRoundRect(x, y, pillW, pillH, 12, 12);
                g2.setColor(AppTheme.DANGER_BORDER);
                g2.drawRoundRect(x, y, pillW, pillH, 12, 12);
            }

            g2.dispose();
            super.paintComponent(g);
        }
    }
}
