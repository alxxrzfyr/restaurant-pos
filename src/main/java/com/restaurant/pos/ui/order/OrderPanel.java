package com.restaurant.pos.ui.order;

import com.restaurant.pos.AppContext;
import com.restaurant.pos.exception.ValidationException;
import com.restaurant.pos.model.Cart;
import com.restaurant.pos.model.CartLine;
import com.restaurant.pos.model.Category;
import com.restaurant.pos.model.CheckoutResult;
import com.restaurant.pos.model.MenuItem;
import com.restaurant.pos.model.Money;
import com.restaurant.pos.model.OrderType;
import com.restaurant.pos.service.OrderTotals;
import com.restaurant.pos.ui.components.InputFilters;
import com.restaurant.pos.ui.components.PrimaryButton;
import com.restaurant.pos.ui.components.SecondaryButton;
import com.restaurant.pos.ui.components.SquirclePanel;
import com.restaurant.pos.ui.format.DisplayLabels;
import com.restaurant.pos.ui.theme.AppTheme;
import com.restaurant.pos.ui.theme.Icons;
import com.restaurant.pos.ui.theme.Squircle;
import com.restaurant.pos.util.MoneyFormatter;
import com.restaurant.pos.validation.Validator;
import net.miginfocom.swing.MigLayout;

import javax.swing.BorderFactory;
import javax.swing.ButtonGroup;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JRadioButton;
import javax.swing.JScrollPane;
import javax.swing.JTabbedPane;
import javax.swing.JTextField;
import javax.swing.JViewport;
import javax.swing.Scrollable;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Frame;
import java.awt.GridLayout;
import java.awt.LayoutManager;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

public final class OrderPanel extends JPanel {

    private static final int TILE_WIDTH = 200;
    private static final int TILE_HEIGHT = 205;
    private static final int GRID_COLUMNS = 3;
    private static final int TOUCH_TARGET = 46;

    private final AppContext context;
    private final long cashierId;
    private final String cashierName;
    private final Cart cart = new Cart();

    private final Map<Long, CartRow> cartRows = new HashMap<>();
    private final JPanel cartItems = new ViewportPanel(
            new MigLayout("insets 0, wrap 1, fillx, gapy 0, hidemode 3", "[grow, fill]"));
    private final ReceiptDragScroller receiptDragScroller = new ReceiptDragScroller();
    private final JLabel emptyCartLabel = new JLabel("Choose a menu item to start an order.", SwingConstants.CENTER);
    private final JButton payButton = new PrimaryButton("Pay");
    private final JLabel subtotalLabel = new JLabel();
    private final JLabel vatLabel = new JLabel();
    private final JLabel totalLabel = new JLabel();
    private final JRadioButton dineInRadio = new JRadioButton(DisplayLabels.orderType(OrderType.DINE_IN), true);
    private final JRadioButton takeOutRadio = new JRadioButton(DisplayLabels.orderType(OrderType.TAKE_OUT));
    private final JTextField tableNumberField = new JTextField(8);
    private final JTextField notesField = new JTextField(20);
    private final JTabbedPane menuTabs = new JTabbedPane();

    public OrderPanel(AppContext context, long cashierId, String cashierName) {
        super(new MigLayout("insets 0, fill", "[400:36%:460,fill]20[grow,fill]", "[grow,fill]"));
        this.context = context;
        this.cashierId = cashierId;
        this.cashierName = cashierName;
        setBackground(AppTheme.BACKGROUND);
        setBorder(BorderFactory.createEmptyBorder(20, 20, 20, 20));

        add(buildCartPanel(), "grow");
        add(buildMenuPanel(), "grow");
        InputFilters.tableNumber(tableNumberField, 16);
        InputFilters.maxLength(notesField, 200);
        refreshTotals();
        addComponentListener(new java.awt.event.ComponentAdapter() {
            @Override
            public void componentShown(java.awt.event.ComponentEvent e) {
                refreshMenu();
            }
        });
    }

    private JPanel buildMenuPanel() {
        JPanel panel = new JPanel(new BorderLayout());
        panel.setBackground(AppTheme.BACKGROUND);

        menuTabs.setFont(AppTheme.titleFont(AppTheme.FONT_SIZE_TABLE_HEADER));
        menuTabs.setTabLayoutPolicy(JTabbedPane.SCROLL_TAB_LAYOUT);
        refreshMenu();

        panel.add(menuTabs, BorderLayout.CENTER);
        return panel;
    }

    public void refreshMenu() {
        int selectedIndex = menuTabs.getSelectedIndex();
        String selectedTitle = selectedIndex >= 0 ? menuTabs.getTitleAt(selectedIndex) : null;

        List<Category> categories = context.categoryService().findAllOrdered();
        List<MenuItem> allItems = context.menuService().findAllAvailable();
        Map<Long, List<MenuItem>> itemsByCategory = allItems.stream()
                .collect(Collectors.groupingBy(MenuItem::categoryId));

        menuTabs.removeAll();
        int restoreIndex = -1;
        for (int i = 0; i < categories.size(); i++) {
            Category category = categories.get(i);
            List<MenuItem> items = itemsByCategory.getOrDefault(category.id(), List.of());
            menuTabs.addTab(category.name(), buildMenuGrid(items));
            if (selectedTitle != null && selectedTitle.equals(category.name())) {
                restoreIndex = i;
            }
        }
        if (restoreIndex >= 0) {
            menuTabs.setSelectedIndex(restoreIndex);
        }
        menuTabs.revalidate();
        menuTabs.repaint();

        reconcileCartWithMenu(allItems);
    }

    private void reconcileCartWithMenu(List<MenuItem> availableItems) {
        if (cart.isEmpty()) {
            refreshTotals();
            return;
        }
        Map<Long, MenuItem> availableById = new HashMap<>();
        for (MenuItem item : availableItems) {
            if (item.id() != null) {
                availableById.put(item.id(), item);
            }
        }
        List<String> removedNames = new ArrayList<>();
        for (CartLine line : cart.lines()) {
            MenuItem fresh = availableById.get(line.menuItem().id());
            if (fresh == null) {
                cart.removeLine(line.menuItem());
                removedNames.add(line.menuItem().name());
            } else {
                cart.setQuantity(fresh, line.quantity());
            }
        }
        cartItems.removeAll();
        cartItems.add(emptyCartLabel, "growx, h " + TOUCH_TARGET + "!");
        cartRows.clear();
        refreshCart();

        if (!removedNames.isEmpty()) {
            JOptionPane.showMessageDialog(this,
                    "Removed unavailable item(s) from the current order: " + String.join(", ", removedNames),
                    "Menu updated", JOptionPane.WARNING_MESSAGE);
        }
    }

    private JScrollPane buildMenuGrid(List<MenuItem> items) {
        int rows = Math.max(1, (items.size() + GRID_COLUMNS - 1) / GRID_COLUMNS);
        JPanel grid = new JPanel(new GridLayout(rows, GRID_COLUMNS, 16, 16));
        grid.setBackground(AppTheme.BACKGROUND);
        grid.setBorder(BorderFactory.createEmptyBorder(16, 16, 16, 16));

        for (MenuItem item : items) {
            grid.add(createMenuTile(item));
        }

        int emptyCells = (rows * GRID_COLUMNS) - items.size();
        for (int i = 0; i < emptyCells; i++) {
            JPanel spacer = new JPanel();
            spacer.setOpaque(false);
            grid.add(spacer);
        }

        JPanel wrapper = new ViewportPanel(new BorderLayout());
        wrapper.setBackground(AppTheme.BACKGROUND);
        wrapper.add(grid, BorderLayout.NORTH);

        JScrollPane scrollPane = new JScrollPane(wrapper);
        scrollPane.setBorder(null);
        scrollPane.getViewport().setBackground(AppTheme.BACKGROUND);
        scrollPane.getVerticalScrollBar().setUnitIncrement(20);
        return scrollPane;
    }

    private static final class ViewportPanel extends JPanel implements Scrollable {
        ViewportPanel(LayoutManager layout) {
            super(layout);
        }

        @Override
        public Dimension getPreferredScrollableViewportSize() {
            return getPreferredSize();
        }

        @Override
        public int getScrollableUnitIncrement(Rectangle visible, int orientation, int direction) {
            return 20;
        }

        @Override
        public int getScrollableBlockIncrement(Rectangle visible, int orientation, int direction) {
            return Math.max(20, (orientation == SwingConstants.VERTICAL ? visible.height : visible.width) - 20);
        }

        @Override
        public boolean getScrollableTracksViewportWidth() {
            return true;
        }

        @Override
        public boolean getScrollableTracksViewportHeight() {
            return getParent() instanceof JViewport viewport && viewport.getHeight() >= getPreferredSize().height;
        }
    }

    private static final int MAX_CACHED_IMAGES = 128;
    private static final Map<String, java.awt.image.BufferedImage> IMAGE_CACHE =
            java.util.Collections.synchronizedMap(new java.util.LinkedHashMap<>(64, 0.75f, true) {
                @Override
                protected boolean removeEldestEntry(Map.Entry<String, java.awt.image.BufferedImage> eldest) {
                    return size() > MAX_CACHED_IMAGES;
                }
            });

    private static java.awt.image.BufferedImage loadImage(String imagePath) {
        if (imagePath == null || imagePath.isBlank()) return null;
        java.awt.image.BufferedImage cached = IMAGE_CACHE.get(imagePath);
        if (cached != null) return cached;
        java.io.File file = new java.io.File(imagePath);
        if (!file.exists()) return null;
        try {
            java.awt.image.BufferedImage raw = javax.imageio.ImageIO.read(file);
            if (raw != null) {
                IMAGE_CACHE.put(imagePath, raw);
            }
            return raw;
        } catch (Exception e) {
            return null;
        }
    }

    private JPanel createMenuTile(MenuItem item) {
        JPanel tile = new SquirclePanel(new MigLayout("insets 10, fill, wrap 1, gapy 8", "[grow, fill]", "[grow, fill][pref!]"));
        tile.setBackground(AppTheme.CARD);
        tile.setBorder(Squircle.border(AppTheme.BORDER, Squircle.PANEL_RADIUS));
        tile.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        tile.setPreferredSize(new Dimension(TILE_WIDTH, TILE_HEIGHT));
        tile.setMinimumSize(new Dimension(150, 175));

        java.awt.image.BufferedImage img = loadImage(item.imagePath());
        ScaledImagePanel imgContainer = new ScaledImagePanel(img);
        tile.add(imgContainer, "grow");

        JPanel infoPanel = new JPanel(new MigLayout("insets 4 4 2 4, wrap 1, fillx", "[center]", "[]2[]"));
        infoPanel.setOpaque(false);

        JLabel nameLabel = new JLabel(item.name());
        nameLabel.setFont(AppTheme.titleFont(AppTheme.FONT_SIZE_TABLE_HEADER));
        nameLabel.setForeground(AppTheme.TEXT_PRIMARY);
        nameLabel.setHorizontalAlignment(JLabel.CENTER);

        JLabel priceLabel = new JLabel(MoneyFormatter.format(item.price()));
        priceLabel.setFont(AppTheme.titleFont(13));
        priceLabel.setForeground(AppTheme.ACCENT);
        priceLabel.setHorizontalAlignment(JLabel.CENTER);

        infoPanel.add(nameLabel, "growx");
        infoPanel.add(priceLabel, "growx");

        tile.add(infoPanel, "growx, align center");

        tile.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override
            public void mousePressed(java.awt.event.MouseEvent e) {
                if (SwingUtilities.isLeftMouseButton(e)) {
                    addItemToCart(item);
                }
            }

        });

        return tile;
    }

    private void addItemToCart(MenuItem item) {
        if (cart.quantityOf(item) >= Cart.MAX_LINE_QUANTITY) {
            JOptionPane.showMessageDialog(this,
                    "Maximum quantity of " + Cart.MAX_LINE_QUANTITY + " reached for " + item.name() + ".",
                    "Quantity limit", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        try {
            cart.addItem(item);
            refreshCart();
        } catch (ValidationException ex) {
            JOptionPane.showMessageDialog(this,
                    InputFilters.safeErrorMessage(ex, "Cannot add more of this item."),
                    "Quantity limit", JOptionPane.INFORMATION_MESSAGE);
        }
    }

    private static final class ScaledImagePanel extends JPanel {
        private static final Icon PLACEHOLDER = Icons.utensils(AppTheme.TEXT_MUTED, 22);
        private final java.awt.image.BufferedImage image;

        ScaledImagePanel(java.awt.image.BufferedImage image) {
            this.image = image;
            setOpaque(false);
        }

        @Override
        protected void paintComponent(java.awt.Graphics g) {
            super.paintComponent(g);
            int panelW = getWidth();
            int panelH = getHeight();
            if (panelW <= 0 || panelH <= 0) return;

            if (image == null) {
                java.awt.Graphics2D g2 = (java.awt.Graphics2D) g.create();
                g2.setRenderingHint(java.awt.RenderingHints.KEY_ANTIALIASING, java.awt.RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(AppTheme.BORDER_SUBTLE);
                g2.fill(Squircle.shape(2, 2, panelW - 4, panelH - 4, Squircle.CONTROL_RADIUS));
                PLACEHOLDER.paintIcon(this, g2, (panelW - PLACEHOLDER.getIconWidth()) / 2,
                        (panelH - PLACEHOLDER.getIconHeight()) / 2);
                g2.dispose();
                return;
            }

            java.awt.Graphics2D g2 = (java.awt.Graphics2D) g.create();
            g2.setRenderingHint(java.awt.RenderingHints.KEY_INTERPOLATION, java.awt.RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g2.setRenderingHint(java.awt.RenderingHints.KEY_RENDERING, java.awt.RenderingHints.VALUE_RENDER_QUALITY);
            g2.setRenderingHint(java.awt.RenderingHints.KEY_ANTIALIASING, java.awt.RenderingHints.VALUE_ANTIALIAS_ON);

            int imgW = image.getWidth();
            int imgH = image.getHeight();

            int padding = 4;
            int availW = Math.max(1, panelW - (padding * 2));
            int availH = Math.max(1, panelH - (padding * 2));

            double scale = Math.min((double) availW / imgW, (double) availH / imgH);
            int drawW = Math.max(1, (int) Math.round(imgW * scale));
            int drawH = Math.max(1, (int) Math.round(imgH * scale));

            int drawX = (panelW - drawW) / 2;
            int drawY = (panelH - drawH) / 2;

            g2.drawImage(image, drawX, drawY, drawW, drawH, null);
            g2.dispose();
        }
    }

    private JPanel buildCartPanel() {
        JPanel panel = new SquirclePanel(new MigLayout("insets 18, wrap 1, fill", "[grow,fill]"));

        JPanel heading = new JPanel(new MigLayout("insets 0, fillx", "[grow][]"));
        heading.setOpaque(false);
        JLabel title = new JLabel("Current order");
        title.setFont(AppTheme.titleFont(AppTheme.FONT_SIZE_PAGE_TITLE));
        title.setForeground(AppTheme.TEXT_PRIMARY);
        heading.add(title);
        JButton clearButton = new SecondaryButton("Clear order");
        clearButton.addActionListener(event -> confirmClearOrder());
        heading.add(clearButton, "h " + TOUCH_TARGET + "!");
        panel.add(heading, "growx, gapbottom 4");

        JPanel orderType = new JPanel(new MigLayout("insets 0, fillx", "[grow,fill][grow,fill]"));
        orderType.setOpaque(false);
        ButtonGroup types = new ButtonGroup();
        types.add(dineInRadio);
        types.add(takeOutRadio);
        for (JRadioButton option : List.of(dineInRadio, takeOutRadio)) {
            option.setOpaque(false);
            option.setFont(AppTheme.boldBodyFont());
            option.setBorder(BorderFactory.createEmptyBorder(0, 12, 0, 12));
            orderType.add(option, "h " + TOUCH_TARGET + "!");
        }
        panel.add(orderType, "growx, gapbottom 4");

        JPanel fields = new JPanel(new MigLayout("insets 0, wrap 2, hidemode 3", "[64!,fill][grow,fill]"));
        fields.setOpaque(false);
        JLabel tableLabel = fieldLabel("Table #", tableNumberField);
        JLabel notesLabel = fieldLabel("Notes", notesField);
        fields.add(tableLabel);
        fields.add(tableNumberField, "h " + TOUCH_TARGET + "!");
        fields.add(notesLabel);
        fields.add(notesField, "h " + TOUCH_TARGET + "!");
        dineInRadio.addItemListener(event -> {
            boolean dineIn = dineInRadio.isSelected();
            tableLabel.setVisible(dineIn);
            tableNumberField.setVisible(dineIn);
            fields.revalidate();
            fields.repaint();
        });
        panel.add(fields, "growx, gapbottom 8");

        panel.add(buildCartList(), "grow, push, hmin 105, gapbottom 8");

        JPanel totalsPanel = new JPanel(new MigLayout("insets 4 3 6 3, wrap 2", "[grow][right]"));
        totalsPanel.setOpaque(false);
        totalsPanel.setBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, AppTheme.BORDER));
        addTotalRow(totalsPanel, "Subtotal", subtotalLabel, false);
        addTotalRow(totalsPanel, "VAT", vatLabel, false);
        addTotalRow(totalsPanel, "Total due", totalLabel, true);
        panel.add(totalsPanel, "growx, gapbottom 6");

        payButton.setFont(AppTheme.titleFont(AppTheme.FONT_SIZE_SECTION_HEADER));
        payButton.addActionListener(event -> openPaymentDialog());
        panel.add(payButton, "growx, h 54!");
        return panel;
    }

    private static JLabel fieldLabel(String text, JTextField field) {
        JLabel label = new JLabel(text);
        label.setFont(AppTheme.bodyFont());
        label.setForeground(AppTheme.TEXT_SECONDARY);
        label.setLabelFor(field);
        field.setFont(AppTheme.bodyFont());
        return label;
    }

    private JPanel buildCartList() {
        JPanel list = new JPanel(new BorderLayout());
        list.setBackground(AppTheme.CARD);
        list.setBorder(BorderFactory.createLineBorder(AppTheme.BORDER));
        cartItems.setBackground(AppTheme.CARD);

        JScrollPane scroll = new JScrollPane(cartItems, JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED,
                JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.setBorder(null);
        scroll.getVerticalScrollBar().setPreferredSize(new Dimension(20, 0));
        scroll.getVerticalScrollBar().setUnitIncrement(TOUCH_TARGET);
        list.add(scroll, BorderLayout.CENTER);
        receiptDragScroller.attach(cartItems);

        emptyCartLabel.setFont(AppTheme.bodyFont());
        emptyCartLabel.setForeground(AppTheme.TEXT_SECONDARY);
        cartItems.add(emptyCartLabel, "growx, h " + TOUCH_TARGET + "!");
        return list;
    }

    private static final class ReceiptDragScroller extends MouseAdapter {
        private int pressedY;
        private int initialScroll;

        void attach(java.awt.Component component) {
            component.addMouseListener(this);
            component.addMouseMotionListener(this);
        }

        @Override
        public void mousePressed(MouseEvent event) {
            if (SwingUtilities.isLeftMouseButton(event) && viewport(event) instanceof JViewport view) {
                pressedY = SwingUtilities.convertPoint(event.getComponent(), event.getPoint(), view).y;
                initialScroll = view.getViewPosition().y;
            }
        }

        @Override
        public void mouseDragged(MouseEvent event) {
            if ((event.getModifiersEx() & MouseEvent.BUTTON1_DOWN_MASK) == 0
                    || !(viewport(event) instanceof JViewport view)) {
                return;
            }
            int y = SwingUtilities.convertPoint(event.getComponent(), event.getPoint(), view).y;
            int max = Math.max(0, view.getViewSize().height - view.getExtentSize().height);
            view.setViewPosition(new Point(0, Math.clamp(initialScroll + pressedY - y, 0, max)));
        }

        private static java.awt.Container viewport(MouseEvent event) {
            return SwingUtilities.getAncestorOfClass(JViewport.class, event.getComponent());
        }
    }

    private void confirmClearOrder() {
        if (!cart.isEmpty()) {
            String[] options = {"Keep order", "Clear order"};
            int choice = JOptionPane.showOptionDialog(this, "Remove all items and notes from this order?",
                    "Clear order", JOptionPane.DEFAULT_OPTION, JOptionPane.WARNING_MESSAGE, null, options, options[0]);
            if (choice != 1) {
                return;
            }
        }
        resetOrder();
    }

    private void resetOrder() {
        cart.clear();
        dineInRadio.setSelected(true);
        tableNumberField.setText("");
        notesField.setText("");
        refreshCart();
    }

    private void addTotalRow(JPanel panel, String label, JLabel valueLabel, boolean bold) {
        JLabel caption = new JLabel(label);
        Font font = bold
                ? AppTheme.titleFont(AppTheme.FONT_SIZE_SECTION_HEADER)
                : AppTheme.bodyFont();
        caption.setFont(font);
        caption.setForeground(bold ? AppTheme.TEXT_PRIMARY : AppTheme.TEXT_SECONDARY);

        valueLabel.setFont(bold ? AppTheme.titleFont(AppTheme.FONT_SIZE_PAGE_TITLE) : AppTheme.bodyFont());
        valueLabel.setForeground(bold ? AppTheme.ACCENT : AppTheme.TEXT_PRIMARY);
        valueLabel.setHorizontalAlignment(SwingConstants.RIGHT);
        valueLabel.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, 4));

        panel.add(caption, "gaptop 4, growx");
        panel.add(valueLabel, "gaptop 4, wmin 116, growx");
    }

    private void refreshCart() {
        List<CartLine> lines = cart.lines();
        cartRows.entrySet().removeIf(entry -> {
            if (cart.quantityOf(entry.getValue().item) > 0) {
                return false;
            }
            cartItems.remove(entry.getValue());
            return true;
        });
        for (CartLine line : lines) {
            CartRow row = cartRows.computeIfAbsent(line.menuItem().id(), id -> {
                CartRow created = new CartRow(line.menuItem());
                cartItems.add(created, "growx");
                return created;
            });
            row.update(line);
        }
        emptyCartLabel.setVisible(lines.isEmpty());
        cartItems.revalidate();
        cartItems.repaint();
        refreshTotals();
    }

    private void refreshTotals() {
        payButton.setEnabled(!cart.isEmpty());
        if (cart.isEmpty()) {
            subtotalLabel.setText(MoneyFormatter.format(Money.ZERO));
            vatLabel.setText(MoneyFormatter.format(Money.ZERO));
            totalLabel.setText(MoneyFormatter.format(Money.ZERO));
            return;
        }
        OrderTotals totals = context.orderService().calculateTotals(cart);
        subtotalLabel.setText(MoneyFormatter.format(totals.subtotal()));
        vatLabel.setText(MoneyFormatter.format(totals.vat()));
        totalLabel.setText(MoneyFormatter.format(totals.totalDue()));
    }

    private void openPaymentDialog() {
        if (cart.isEmpty()) return;

        boolean dineIn = dineInRadio.isSelected();
        String tableNumber = dineIn ? optionalText(tableNumberField) : null;
        String notes = optionalText(notesField);
        try {
            if (tableNumber != null) {
                Validator.requireOptionalTableNumber(tableNumber);
            }
            if (notes != null) {
                Validator.requireOptionalText(notes, "Notes", 200);
            }
        } catch (ValidationException ex) {
            JOptionPane.showMessageDialog(this,
                    InputFilters.safeErrorMessage(ex, "Invalid order details."),
                    "Invalid order details", JOptionPane.ERROR_MESSAGE);
            return;
        }

        cart.setOrderType(dineIn ? OrderType.DINE_IN : OrderType.TAKE_OUT);
        cart.setTableNumber(tableNumber);
        cart.setNotes(notes);

        Frame owner = (Frame) SwingUtilities.getWindowAncestor(this);
        OrderTotals totals = context.orderService().calculateTotals(cart);

        PaymentDialog dialog = new PaymentDialog(owner, context, cart, totals, cashierId, cashierName);
        dialog.setVisible(true);

        CheckoutResult result = dialog.getResult();
        if (result != null) {
            ReceiptDialog receiptDialog = new ReceiptDialog(owner, context, result);
            receiptDialog.setVisible(true);

            resetOrder();
        }
    }

    private static String optionalText(JTextField field) {
        String text = field.getText().trim();
        return text.isEmpty() ? null : text;
    }

    private final class CartRow extends JPanel {
        private final MenuItem item;
        private final JLabel quantity = new JLabel("", SwingConstants.CENTER);
        private final JLabel lineTotal = new JLabel();
        private final JButton decrease;

        CartRow(MenuItem item) {
            super(new MigLayout("insets 6 8 6 8, fillx", "[grow,fill]6[]4[24!,center]4[]6[84:84:,right]"));
            this.item = item;
            setBackground(AppTheme.CARD);
            setBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, AppTheme.BORDER_SUBTLE));

            JLabel name = new JLabel(item.name());
            name.setFont(AppTheme.boldBodyFont());
            name.setToolTipText(item.name());
            add(name, "wmin 0");
            receiptDragScroller.attach(this);
            receiptDragScroller.attach(name);

            decrease = quantityButton("\u2212", "Remove one " + item.name(), () -> {
                cart.removeOneUnit(item);
                refreshCart();
            });
            add(decrease, touchSize());
            quantity.setFont(AppTheme.boldBodyFont());
            add(quantity);
            receiptDragScroller.attach(quantity);
            add(quantityButton("+", "Add one " + item.name(), () -> addItemToCart(item)), touchSize());
            lineTotal.setFont(AppTheme.bodyFont());
            add(lineTotal, "right");
            receiptDragScroller.attach(lineTotal);
        }

        void update(CartLine line) {
            quantity.setText(Integer.toString(line.quantity()));
            lineTotal.setText(MoneyFormatter.format(line.lineTotal()));
            String action = line.quantity() == 1 ? "Remove " : "Remove one ";
            decrease.setToolTipText(action + item.name());
            decrease.getAccessibleContext().setAccessibleName(action + item.name());
        }
    }

    private static JButton quantityButton(String symbol, String label, Runnable action) {
        JButton button = new JButton(symbol);
        button.setFont(AppTheme.titleFont(20));
        button.setMargin(new java.awt.Insets(0, 0, 0, 0));
        button.setToolTipText(label);
        button.getAccessibleContext().setAccessibleName(label);
        button.addActionListener(event -> action.run());
        return button;
    }

    private static String touchSize() {
        return "w " + TOUCH_TARGET + "!, h " + TOUCH_TARGET + "!";
    }
}
