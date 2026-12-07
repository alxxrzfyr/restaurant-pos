package com.restaurant.pos.ui.order;

import com.restaurant.pos.AppContext;
import com.restaurant.pos.exception.AuthenticationException;
import com.restaurant.pos.exception.ValidationException;
import com.restaurant.pos.model.User;
import com.restaurant.pos.ui.components.InputFilters;
import com.restaurant.pos.ui.theme.AppTheme;
import com.restaurant.pos.ui.theme.Icons;
import com.restaurant.pos.validation.Validator;
import net.miginfocom.swing.MigLayout;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextField;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Frame;
import java.util.Arrays;

public final class ConfirmVoidDialog extends JDialog {

    private final AppContext context;
    private final User currentUser;
    private final String orderNumber;

    private final JTextField reasonField = new JTextField(20);
    private final JPasswordField passwordField = new JPasswordField(20);
    private final JLabel errorLabel = new JLabel(" ");
    private final JButton confirmBtn = new JButton("Void order");

    private String confirmedReason = null;

    public ConfirmVoidDialog(Frame owner, AppContext context, User currentUser, String orderNumber) {
        super(owner, "Void order #" + orderNumber, true);
        this.context = context;
        this.currentUser = currentUser;
        this.orderNumber = orderNumber;

        InputFilters.maxLength(reasonField, 200);
        InputFilters.maxLength(passwordField, 128);

        setContentPane(buildContent());
        getRootPane().setDefaultButton(confirmBtn);
        InputFilters.bindEscapeToDispose(this);
        pack();
        setLocationRelativeTo(owner);
        setResizable(false);
    }

    public String getConfirmedReason() {
        return confirmedReason;
    }

    private JPanel buildContent() {
        JPanel panel = new JPanel(new MigLayout("fillx, insets 24, wrap 1", "[340!]"));
        panel.setBackground(AppTheme.CARD);

        JLabel title = new JLabel("Void order #" + orderNumber);
        title.setFont(AppTheme.titleFont(AppTheme.FONT_SIZE_SECTION_HEADER));
        title.setForeground(AppTheme.DANGER);
        panel.add(title, "gapbottom 6");

        JLabel info = new JLabel("<html>Voiding removes this order from sales totals.<br>Handle any refund separately.</html>");
        info.setFont(AppTheme.bodyFont());
        info.setForeground(AppTheme.TEXT_SECONDARY);
        panel.add(info, "gapbottom 12");

        JLabel reasonLabel = new JLabel("Reason for voiding");
        reasonLabel.setLabelFor(reasonField);
        reasonLabel.setFont(AppTheme.bodyFont());
        reasonLabel.setForeground(AppTheme.TEXT_PRIMARY);
        panel.add(reasonLabel, "gapbottom 4");

        reasonField.setFont(AppTheme.bodyFont());
        panel.add(reasonField, "growx, h 36!, gapbottom 12");

        JLabel passLabel = new JLabel("Administrator password");
        passLabel.setLabelFor(passwordField);
        passLabel.setFont(AppTheme.bodyFont());
        passLabel.setForeground(AppTheme.TEXT_PRIMARY);
        panel.add(passLabel, "gapbottom 4");

        passwordField.setFont(AppTheme.bodyFont());
        panel.add(passwordField, "growx, h 36!, gapbottom 6");

        errorLabel.setFont(AppTheme.captionFont());
        errorLabel.setForeground(AppTheme.DANGER);
        panel.add(errorLabel, "gapbottom 14");

        JPanel buttonPanel = new JPanel(new MigLayout("insets 0", "[grow]10[grow]"));
        buttonPanel.setOpaque(false);

        JButton cancelBtn = new JButton("Cancel");
        cancelBtn.setFont(AppTheme.bodyFont());
        cancelBtn.setBackground(AppTheme.CARD);
        cancelBtn.setBorder(BorderFactory.createEmptyBorder(8, 16, 8, 16));
        cancelBtn.setFocusPainted(false);
        cancelBtn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        cancelBtn.addActionListener(e -> dispose());

        confirmBtn.setFont(AppTheme.titleFont(AppTheme.FONT_SIZE_BODY));
        confirmBtn.setIcon(Icons.xCircle(Color.WHITE, 16));
        confirmBtn.setIconTextGap(6);
        confirmBtn.setBackground(AppTheme.DANGER);
        confirmBtn.setForeground(Color.WHITE);
        confirmBtn.setBorder(BorderFactory.createEmptyBorder(8, 16, 8, 16));
        confirmBtn.setFocusPainted(false);
        confirmBtn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        confirmBtn.addActionListener(e -> onConfirmVoid());

        buttonPanel.add(cancelBtn, "growx, h 40!");
        buttonPanel.add(confirmBtn, "growx, h 40!");

        panel.add(buttonPanel, "growx");

        return panel;
    }

    private void onConfirmVoid() {
        confirmBtn.setEnabled(false);
        errorLabel.setText(" ");
        String reason = reasonField.getText().trim();
        char[] password = passwordField.getPassword();
        try {
            Validator.requireValidReason(reason, "Void reason");
            if (password.length == 0) {
                errorLabel.setText("Password cannot be empty.");
                return;
            }

            context.authService().verifyCurrentUserPassword(currentUser, password);
            confirmedReason = reason;
            dispose();
        } catch (ValidationException ex) {
            errorLabel.setText(InputFilters.safeErrorMessage(ex, "Please enter a valid void reason."));
        } catch (AuthenticationException ex) {
            passwordField.setText("");
            errorLabel.setText("Incorrect password. Void denied.");
        } catch (Exception ex) {
            passwordField.setText("");
            errorLabel.setText(InputFilters.safeErrorMessage(ex, "Could not verify password."));
        } finally {
            Arrays.fill(password, '\0');
            if (confirmedReason == null) {
                confirmBtn.setEnabled(true);
            }
        }
    }
}
