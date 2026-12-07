package com.restaurant.pos.ui.order;

import com.restaurant.pos.AppContext;
import com.restaurant.pos.exception.InsufficientPaymentException;
import com.restaurant.pos.model.Cart;
import com.restaurant.pos.model.CheckoutResult;
import com.restaurant.pos.model.Money;
import com.restaurant.pos.model.PaymentMethod;
import com.restaurant.pos.service.OrderTotals;
import com.restaurant.pos.ui.components.InputFilters;
import com.restaurant.pos.ui.components.PrimaryButton;
import com.restaurant.pos.ui.components.SecondaryButton;
import com.restaurant.pos.ui.components.SquirclePanel;
import com.restaurant.pos.ui.theme.AppTheme;
import com.restaurant.pos.ui.theme.Icons;
import com.restaurant.pos.ui.theme.Squircle;
import com.restaurant.pos.util.MoneyFormatter;
import net.miginfocom.swing.MigLayout;

import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.KeyStroke;
import javax.swing.SwingConstants;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Font;
import java.awt.Frame;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Insets;
import java.awt.RenderingHints;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.util.ArrayList;
import java.util.List;

final class PaymentDialog extends JDialog {

    private static final int BUTTON_HEIGHT = 48;
    private static final int INPUT_HEIGHT = 48;

    private final AppContext context;
    private final Cart cart;
    private final OrderTotals totals;
    private final long cashierId;
    private final String cashierName;

    private PaymentMethod selectedMethod = PaymentMethod.CASH;
    private final List<MethodCardButton> methodButtons = new ArrayList<>();
    private final List<JButton> cashOnlyButtons = new ArrayList<>();

    private final JTextField tenderedField = new JTextField(14);
    private final JLabel changeLabel = new JLabel("Enter the cash received or choose an amount.");
    private final JLabel errorLabel = new JLabel(" ");
    private final JPanel changeCard = new SquirclePanel(new BorderLayout(8, 0));

    private final StringBuilder digits = new StringBuilder();
    private PrimaryButton confirmBtn;
    private CheckoutResult result;

    PaymentDialog(Frame owner, AppContext context, Cart cart, OrderTotals totals,
                  long cashierId, String cashierName) {
        super(owner, "Take payment", true);
        this.context = context;
        this.cart = cart;
        this.totals = totals;
        this.cashierId = cashierId;
        this.cashierName = cashierName;

        setContentPane(buildContent());
        pack();
        setLocationRelativeTo(owner);
        setResizable(false);

        setupShortcuts();
        updateDisplayFromDigits();
    }

    CheckoutResult getResult() {
        return result;
    }

    private void setupShortcuts() {
        var inputMap = getRootPane().getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW);
        var actionMap = getRootPane().getActionMap();

        InputFilters.bindEscapeToDispose(this);
        bindKey(inputMap, actionMap, KeyStroke.getKeyStroke(KeyEvent.VK_BACK_SPACE, 0), "backspace", this::onBackspace);
        bindKey(inputMap, actionMap, KeyStroke.getKeyStroke(KeyEvent.VK_DELETE, 0), "clear", this::onClearAll);
        for (int i = 0; i <= 9; i++) {
            final char digit = (char) ('0' + i);
            bindKey(inputMap, actionMap, KeyStroke.getKeyStroke(digit), "digit_" + i, () -> appendDigit(digit));
            bindKey(inputMap, actionMap, KeyStroke.getKeyStroke(KeyEvent.VK_NUMPAD0 + i, 0), "numpad_" + i, () -> appendDigit(digit));
        }
    }

    private static void bindKey(javax.swing.InputMap inputMap, javax.swing.ActionMap actionMap,
                                KeyStroke key, String name, Runnable action) {
        inputMap.put(key, name);
        actionMap.put(name, new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                action.run();
            }
        });
    }

    private JPanel buildContent() {
        JPanel root = new JPanel(new BorderLayout(0, 16));
        root.setBackground(AppTheme.CARD);
        root.setBorder(BorderFactory.createEmptyBorder(22, 24, 22, 24));

        JPanel headerPanel = new JPanel(new MigLayout("insets 0, fillx", "[grow][]"));
        headerPanel.setOpaque(false);

        JLabel title = new JLabel("Take payment");
        title.setFont(AppTheme.titleFont(AppTheme.FONT_SIZE_PAGE_TITLE));
        title.setForeground(AppTheme.TEXT_PRIMARY);

        JLabel cashierInfo = new JLabel("Cashier: " + cashierName);
        cashierInfo.setFont(AppTheme.captionFont());
        cashierInfo.setForeground(AppTheme.TEXT_MUTED);
        cashierInfo.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, 4));

        headerPanel.add(title, "growx");
        headerPanel.add(cashierInfo, "align right");
        root.add(headerPanel, BorderLayout.NORTH);

        JPanel splitPane = new JPanel(new MigLayout("insets 0, fill", "[250!]18[390!]", "[grow, fill]"));
        splitPane.setOpaque(false);

        splitPane.add(buildLeftSummaryPane(), "grow");
        splitPane.add(buildRightTypingPane(), "grow");
        root.add(splitPane, BorderLayout.CENTER);

        JPanel footerBar = new JPanel(new MigLayout("insets 14 0 0 0, fillx", "[250!]18[390!]"));
        footerBar.setOpaque(false);

        SecondaryButton cancelBtn = new SecondaryButton("Cancel");
        cancelBtn.setFont(AppTheme.titleFont(AppTheme.FONT_SIZE_BODY));
        cancelBtn.addActionListener(e -> dispose());

        confirmBtn = new PrimaryButton("Record payment", Icons.check(Color.WHITE, 18));
        confirmBtn.setFont(AppTheme.titleFont(AppTheme.FONT_SIZE_BODY));
        confirmBtn.addActionListener(e -> attemptCheckout());
        getRootPane().setDefaultButton(confirmBtn);

        footerBar.add(cancelBtn, "growx, h " + BUTTON_HEIGHT + "!");
        footerBar.add(confirmBtn, "growx, h " + BUTTON_HEIGHT + "!");
        root.add(footerBar, BorderLayout.SOUTH);

        return root;
    }

    private JPanel buildLeftSummaryPane() {
        JPanel panel = new JPanel(new MigLayout("insets 0, fillx, wrap 1"));
        panel.setOpaque(false);

        JPanel orderCard = new SquirclePanel(new MigLayout("insets 14 14 14 14, fillx, wrap 2", "[grow][right]"));
        orderCard.setBackground(AppTheme.BACKGROUND);
        orderCard.setBorder(BorderFactory.createCompoundBorder(
                Squircle.border(AppTheme.BORDER, Squircle.PANEL_RADIUS),
                BorderFactory.createEmptyBorder(0, 0, 0, 0)));

        JLabel summaryTitle = new JLabel("Order summary");
        summaryTitle.setFont(AppTheme.titleFont(11));
        summaryTitle.setForeground(AppTheme.TEXT_MUTED);
        orderCard.add(summaryTitle, "span 2, gapbottom 8");

        int totalItems = cart.lines().stream().mapToInt(com.restaurant.pos.model.CartLine::quantity).sum();
        addSummaryRow(orderCard, "Items", Integer.toString(totalItems));
        addSummaryRow(orderCard, "Subtotal", MoneyFormatter.format(totals.subtotal()));
        String vatRate = totals.vatRatePercent().stripTrailingZeros().toPlainString();
        addSummaryRow(orderCard, "VAT (" + vatRate + "%)", MoneyFormatter.format(totals.vat()));

        if (totals.discount().isPositive()) {
            addSummaryRow(orderCard, "Discount", "- " + MoneyFormatter.format(totals.discount()));
        }

        JPanel totalBadge = new SquirclePanel(new MigLayout("insets 10 12 10 12, fillx", "[grow][right]"));
        totalBadge.setBorder(BorderFactory.createEmptyBorder());
        totalBadge.setBackground(AppTheme.PRIMARY);

        JLabel totalTextLabel = new JLabel("Total due");
        totalTextLabel.setFont(AppTheme.boldBodyFont());
        totalTextLabel.setForeground(Color.WHITE);

        JLabel totalValLabel = new JLabel(MoneyFormatter.format(totals.totalDue()));
        totalValLabel.setFont(AppTheme.titleFont(16));
        totalValLabel.setForeground(Color.WHITE);

        totalBadge.add(totalTextLabel, "align left");
        totalBadge.add(totalValLabel, "align right");

        orderCard.add(totalBadge, "span 2, growx, gaptop 10");
        panel.add(orderCard, "growx, gapbottom 14");

        JLabel methodLabel = new JLabel("Payment method");
        methodLabel.setFont(AppTheme.titleFont(AppTheme.FONT_SIZE_TABLE_HEADER));
        methodLabel.setForeground(AppTheme.TEXT_PRIMARY);
        panel.add(methodLabel, "gapbottom 8");

        MethodCardButton cashBtn = new MethodCardButton("Cash", "Pay with cash", Icons.banknote(AppTheme.TEXT_PRIMARY, 16), PaymentMethod.CASH);
        MethodCardButton debitBtn = new MethodCardButton("Debit card", "Use the card terminal", Icons.creditCard(AppTheme.TEXT_PRIMARY, 16), PaymentMethod.DEBIT_CARD);
        MethodCardButton creditBtn = new MethodCardButton("Credit card", "Use the card terminal", Icons.creditCard(AppTheme.TEXT_PRIMARY, 16), PaymentMethod.CREDIT_CARD);

        methodButtons.add(cashBtn);
        methodButtons.add(debitBtn);
        methodButtons.add(creditBtn);

        cashBtn.setSelectedMethod(true);

        panel.add(cashBtn, "growx, h 44!, gapbottom 6");
        panel.add(debitBtn, "growx, h 44!, gapbottom 6");
        panel.add(creditBtn, "growx, h 44!");

        return panel;
    }

    private void addSummaryRow(JPanel panel, String label, String value) {
        JLabel l = new JLabel(label);
        l.setFont(AppTheme.bodyFont());
        l.setForeground(AppTheme.TEXT_SECONDARY);

        JLabel v = new JLabel(value);
        v.setFont(AppTheme.titleFont(AppTheme.FONT_SIZE_BODY));
        v.setForeground(AppTheme.TEXT_PRIMARY);
        v.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, 4));

        panel.add(l, "gapbottom 5, growx");
        panel.add(v, "gapbottom 5");
    }

    private JPanel buildRightTypingPane() {
        JPanel panel = new JPanel(new MigLayout("insets 0, fillx, wrap 1"));
        panel.setOpaque(false);

        JLabel tenderedLabel = new JLabel("Amount received (₱)");
        tenderedLabel.setFont(AppTheme.titleFont(AppTheme.FONT_SIZE_TABLE_HEADER));
        tenderedLabel.setForeground(AppTheme.TEXT_PRIMARY);
        tenderedLabel.setLabelFor(tenderedField);
        panel.add(tenderedLabel, "growx, gapbottom 4");

        tenderedField.setFont(AppTheme.titleFont(24));
        tenderedField.setHorizontalAlignment(SwingConstants.RIGHT);
        tenderedField.setEditable(false);
        tenderedField.setBackground(AppTheme.BACKGROUND);
        tenderedField.setForeground(AppTheme.TEXT_PRIMARY);
        tenderedField.setMargin(new Insets(4, 16, 4, 16));
        tenderedField.setFocusable(true);
        panel.add(tenderedField, "growx, h " + INPUT_HEIGHT + "!, gapbottom 10");

        JPanel presetPanel = new JPanel(new MigLayout("insets 0", "[grow]8[grow]8[grow]"));
        presetPanel.setOpaque(false);

        JButton exactBtn = createPresetBtn("Exact");
        exactBtn.addActionListener(e -> setAmount(totals.totalDue()));

        JButton p500Btn = createPresetBtn("₱ 500");
        p500Btn.addActionListener(e -> setAmount(Money.of(500)));

        JButton p1000Btn = createPresetBtn("₱ 1,000");
        p1000Btn.addActionListener(e -> setAmount(Money.of(1000)));

        cashOnlyButtons.add(exactBtn);
        cashOnlyButtons.add(p500Btn);
        cashOnlyButtons.add(p1000Btn);

        presetPanel.add(exactBtn, "growx, h 36!");
        presetPanel.add(p500Btn, "growx, h 36!");
        presetPanel.add(p1000Btn, "growx, h 36!");
        panel.add(presetPanel, "growx, gapbottom 10");

        panel.add(buildNumpad(), "growx, gapbottom 10");

        changeCard.setBackground(AppTheme.BACKGROUND);
        changeCard.setBorder(BorderFactory.createCompoundBorder(
                Squircle.border(AppTheme.BORDER, Squircle.PANEL_RADIUS),
                BorderFactory.createEmptyBorder(10, 14, 10, 14)));

        changeLabel.setFont(AppTheme.titleFont(AppTheme.FONT_SIZE_BODY));
        changeLabel.setForeground(AppTheme.TEXT_MUTED);
        changeLabel.setHorizontalAlignment(SwingConstants.CENTER);
        changeCard.add(changeLabel, BorderLayout.CENTER);
        panel.add(changeCard, "growx, gapbottom 4");

        errorLabel.setForeground(AppTheme.DANGER);
        errorLabel.setFont(AppTheme.captionFont());
        errorLabel.setHorizontalAlignment(SwingConstants.CENTER);
        panel.add(errorLabel, "growx");

        return panel;
    }

    private JButton createPresetBtn(String label) {
        JButton btn = new JButton(label);
        btn.setFont(AppTheme.titleFont(AppTheme.FONT_SIZE_BODY));
        btn.setForeground(AppTheme.TEXT_PRIMARY);
        btn.setFocusPainted(false);
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        return btn;
    }

    private PaymentMethod selectedMethod() {
        return selectedMethod;
    }

    private JPanel buildNumpad() {
        JPanel pad = new JPanel(new MigLayout("insets 0, gap 8 8, wrap 3", "[grow,fill][grow,fill][grow,fill]"));
        pad.setOpaque(false);

        int padBtnHeight = 44;
        Font padFont = AppTheme.titleFont(18);

        String[] keys = {"7", "8", "9", "4", "5", "6", "1", "2", "3", "C", "0", "BKSP"};

        for (String key : keys) {
            JButton btn = new JButton();
            btn.setFont(padFont);
            btn.setFocusPainted(false);
            btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));

            if ("C".equals(key)) {
                btn.setText("C");
                btn.setForeground(AppTheme.DANGER);
                btn.addActionListener(e -> onClearAll());
            } else if ("BKSP".equals(key)) {
                btn.setIcon(Icons.backspace(AppTheme.TEXT_SECONDARY, 18));
                btn.addActionListener(e -> onBackspace());
            } else {
                btn.setText(key);
                btn.setForeground(AppTheme.TEXT_PRIMARY);
                btn.addActionListener(e -> appendDigit(key.charAt(0)));
            }

            cashOnlyButtons.add(btn);
            pad.add(btn, "h " + padBtnHeight + "!");
        }

        return pad;
    }

    private void appendDigit(char digit) {
        if (selectedMethod != PaymentMethod.CASH) {
            return;
        }
        errorLabel.setText(" ");
        if (digits.length() == 0 && digit == '0') {
            return;
        }
        if (digits.length() >= 9) {
            return;
        }
        digits.append(digit);
        updateDisplayFromDigits();
    }

    private void onBackspace() {
        if (selectedMethod != PaymentMethod.CASH) {
            return;
        }
        if (digits.length() > 0) {
            digits.deleteCharAt(digits.length() - 1);
            updateDisplayFromDigits();
        }
    }

    private void onClearAll() {
        if (selectedMethod != PaymentMethod.CASH) {
            return;
        }
        digits.setLength(0);
        updateDisplayFromDigits();
    }

    private void setAmount(Money money) {
        digits.setLength(0);
        try {
            long minorUnits = money.toMinorUnits();
            if (minorUnits > 0) {
                String text = Long.toString(minorUnits);
                if (text.length() <= 12) {
                    digits.append(text);
                } else {
                    errorLabel.setText("Amount exceeds supported cash entry limit.");
                }
            }
        } catch (ArithmeticException ex) {
            errorLabel.setText("Amount exceeds supported cash entry limit.");
            return;
        }
        updateDisplayFromDigits();
    }

    private void updateDisplayFromDigits() {
        errorLabel.setText(" ");

        if (selectedMethod != PaymentMethod.CASH) {
            tenderedField.setText(MoneyFormatter.formatPlain(totals.totalDue()));
            changeLabel.setText("Card payment: exact amount charged.");
            changeLabel.setForeground(AppTheme.TEXT_SECONDARY);
            changeCard.setBackground(AppTheme.BACKGROUND);
            changeCard.setBorder(BorderFactory.createCompoundBorder(
                    Squircle.border(AppTheme.BORDER, Squircle.PANEL_RADIUS),
                    BorderFactory.createEmptyBorder(10, 14, 10, 14)));
            return;
        }

        Money currentMoney = getCashBufferAmount();
        tenderedField.setText(MoneyFormatter.formatPlain(currentMoney));

        if ((totals.totalDue().isZero() || !currentMoney.isZero()) && currentMoney.compareTo(totals.totalDue()) >= 0) {
            Money change = currentMoney.subtract(totals.totalDue());
            changeLabel.setText("Change to give: " + MoneyFormatter.format(change));
            changeLabel.setForeground(AppTheme.SUCCESS);
            changeCard.setBackground(AppTheme.SUCCESS_BG);
            changeCard.setBorder(BorderFactory.createCompoundBorder(
                    Squircle.border(AppTheme.SUCCESS_BORDER, Squircle.PANEL_RADIUS),
                    BorderFactory.createEmptyBorder(10, 14, 10, 14)));
        } else {
            changeLabel.setText("Enter the cash received or choose an amount.");
            changeLabel.setForeground(AppTheme.TEXT_MUTED);
            changeCard.setBackground(AppTheme.BACKGROUND);
            changeCard.setBorder(BorderFactory.createCompoundBorder(
                    Squircle.border(AppTheme.BORDER, Squircle.PANEL_RADIUS),
                    BorderFactory.createEmptyBorder(10, 14, 10, 14)));
        }
    }

    private Money getCashBufferAmount() {
        if (digits.length() == 0) {
            return Money.ZERO;
        }
        try {
            long minorUnits = Long.parseLong(digits.toString());
            return Money.ofMinorUnits(minorUnits);
        } catch (NumberFormatException ex) {
            return Money.ZERO;
        }
    }

    private Money getTenderedAmount() {
        if (selectedMethod != PaymentMethod.CASH) {
            return totals.totalDue();
        }
        return getCashBufferAmount();
    }

    private void attemptCheckout() {
        confirmBtn.setEnabled(false);
        errorLabel.setText(" ");

        try {
            Money amountTendered = getTenderedAmount();

            if (totals.totalDue().isPositive() && (amountTendered.isZero() || amountTendered.isNegative())) {
                errorLabel.setText("Enter the amount received.");
                return;
            }
            if (amountTendered.isNegative()) {
                errorLabel.setText("Enter the amount received.");
                return;
            }

            if (selectedMethod() == PaymentMethod.CASH) {
                Money change = context.orderService().calculateChange(totals.totalDue(), amountTendered);
                changeLabel.setText("Change to give: " + MoneyFormatter.format(change));
            }
            result = context.orderService().checkout(cart, cashierId, cashierName, selectedMethod(), amountTendered);
            dispose();
        } catch (InsufficientPaymentException ex) {
            errorLabel.setText("Amount received is too low. Total due: " + MoneyFormatter.format(ex.amountDue()));
        } catch (ArithmeticException ex) {
            errorLabel.setText("Amount exceeds maximum supported total.");
        } catch (RuntimeException ex) {
            errorLabel.setText("Could not record payment: " + InputFilters.safeErrorMessage(ex, "Unexpected error."));
        } finally {
            if (result == null) {
                confirmBtn.setEnabled(true);
            }
        }
    }

    private final class MethodCardButton extends JButton {
        private boolean isSelectedMethod = false;

        MethodCardButton(String title, String subtitle, javax.swing.Icon icon, PaymentMethod method) {
            super();

            setLayout(new BorderLayout(10, 0));
            setBorder(BorderFactory.createEmptyBorder(4, 12, 4, 12));
            setFocusPainted(false);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setContentAreaFilled(false);
            setOpaque(false);

            JLabel iconLabel = new JLabel(icon);
            add(iconLabel, BorderLayout.WEST);

            JPanel textPanel = new JPanel(new MigLayout("insets 0, wrap 1, gapy 0"));
            textPanel.setOpaque(false);

            JLabel titleLbl = new JLabel(title);
            titleLbl.setFont(AppTheme.titleFont(AppTheme.FONT_SIZE_BODY));
            titleLbl.setForeground(AppTheme.TEXT_PRIMARY);

            JLabel subLbl = new JLabel(subtitle);
            subLbl.setFont(AppTheme.captionFont());
            subLbl.setForeground(AppTheme.TEXT_MUTED);

            textPanel.add(titleLbl);
            textPanel.add(subLbl);
            add(textPanel, BorderLayout.CENTER);

            addActionListener(e -> {
                for (MethodCardButton b : methodButtons) {
                    b.setSelectedMethod(b == this);
                }
                selectedMethod = method;
                boolean isCash = method == PaymentMethod.CASH;
                for (JButton btn : cashOnlyButtons) {
                    btn.setEnabled(isCash);
                }
                updateDisplayFromDigits();
            });
        }

        void setSelectedMethod(boolean selected) {
            this.isSelectedMethod = selected;
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

            int w = getWidth();
            int h = getHeight();

            Color fill = isSelectedMethod ? AppTheme.ACCENT_SUBTLE : AppTheme.CARD;
            Color outline = isSelectedMethod || hasFocus() ? AppTheme.ACCENT : AppTheme.BORDER;
            Squircle.fill(g2, 0, 0, w, h, Squircle.CONTROL_RADIUS, fill);
            Squircle.border(outline, Squircle.CONTROL_RADIUS).paintBorder(this, g2, 0, 0, w, h);

            g2.dispose();
            super.paintComponent(g);
        }
    }
}
