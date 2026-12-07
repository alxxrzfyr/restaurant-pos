package com.restaurant.pos.ui.admin;

import com.restaurant.pos.AppContext;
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
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Frame;
import java.util.Arrays;

final class ResetPasswordDialog extends JDialog {

    private final AppContext context;
    private final User currentUser;
    private final User userToReset;

    private final JPasswordField passwordField = new JPasswordField(20);
    private final JPasswordField confirmPasswordField = new JPasswordField(20);
    private final JLabel errorLabel = new JLabel(" ");
    private final JButton saveButton = new JButton("Reset password");

    private boolean saved = false;

    ResetPasswordDialog(Frame owner, AppContext context, User currentUser, User userToReset) {
        super(owner, "Reset password - " + userToReset.username(), true);
        this.context = context;
        this.currentUser = currentUser;
        this.userToReset = userToReset;

        InputFilters.maxLength(passwordField, 128);
        InputFilters.maxLength(confirmPasswordField, 128);

        setContentPane(buildContent());
        getRootPane().setDefaultButton(saveButton);
        InputFilters.bindEscapeToDispose(this);
        pack();
        setLocationRelativeTo(owner);
        setResizable(false);
    }

    boolean isSaved() {
        return saved;
    }

    private JPanel buildContent() {
        JPanel panel = new JPanel(new MigLayout("fillx, insets 24, wrap 2", "[right, 140!][grow,fill]"));
        panel.setBackground(AppTheme.CARD);

        JLabel titleLabel = new JLabel("Reset password for '" + userToReset.username() + "'");
        titleLabel.setFont(AppTheme.titleFont(AppTheme.FONT_SIZE_SECTION_HEADER));
        titleLabel.setForeground(AppTheme.TEXT_PRIMARY);
        panel.add(titleLabel, "span 2, gapbottom 12");

        JLabel passLabel = new JLabel("New password");
        passLabel.setFont(AppTheme.bodyFont());
        passLabel.setForeground(AppTheme.TEXT_SECONDARY);
        panel.add(passLabel);

        passwordField.setFont(AppTheme.bodyFont());
        panel.add(passwordField, "h 36!");

        JLabel confirmLabel = new JLabel("Re-enter password");
        confirmLabel.setFont(AppTheme.bodyFont());
        confirmLabel.setForeground(AppTheme.TEXT_SECONDARY);
        panel.add(confirmLabel);

        confirmPasswordField.setFont(AppTheme.bodyFont());
        panel.add(confirmPasswordField, "h 36!");

        errorLabel.setFont(AppTheme.captionFont());
        errorLabel.setForeground(AppTheme.DANGER);
        panel.add(errorLabel, "span 2, gaptop 4, gapbottom 10");

        saveButton.setFont(AppTheme.titleFont(AppTheme.FONT_SIZE_BODY));
        saveButton.setIcon(Icons.key(Color.WHITE, 16));
        saveButton.setIconTextGap(6);
        saveButton.setBackground(AppTheme.PRIMARY);
        saveButton.setForeground(Color.WHITE);
        saveButton.setFocusPainted(false);
        saveButton.setBorder(BorderFactory.createEmptyBorder(8, 16, 8, 16));
        saveButton.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        saveButton.addActionListener(e -> onSave());

        JButton cancelButton = new JButton("Cancel");
        cancelButton.setFont(AppTheme.bodyFont());
        cancelButton.setBackground(AppTheme.CARD);
        cancelButton.setBorder(BorderFactory.createEmptyBorder(8, 16, 8, 16));
        cancelButton.setFocusPainted(false);
        cancelButton.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        cancelButton.addActionListener(e -> dispose());

        JPanel buttonPanel = new JPanel(new MigLayout("insets 0", "[grow,fill]10[grow,fill]"));
        buttonPanel.setOpaque(false);
        buttonPanel.add(cancelButton, "h 40!");
        buttonPanel.add(saveButton, "h 40!");

        panel.add(buttonPanel, "span 2, gaptop 10");
        return panel;
    }

    private void onSave() {
        saveButton.setEnabled(false);
        errorLabel.setText(" ");
        char[] password = passwordField.getPassword();
        char[] confirm = confirmPasswordField.getPassword();

        try {
            Validator.requireValidPassword(password);
            if (!Arrays.equals(password, confirm)) {
                errorLabel.setText("Passwords do not match.");
                return;
            }

            context.userService().resetPassword(userToReset.id(), password, currentUser.id(), currentUser.username());
            saved = true;
            dispose();
        } catch (ValidationException ex) {
            errorLabel.setText(InputFilters.safeErrorMessage(ex, "Invalid password."));
        } catch (Exception ex) {
            errorLabel.setText(InputFilters.safeErrorMessage(ex, "Could not reset password."));
        } finally {
            Arrays.fill(password, '\0');
            Arrays.fill(confirm, '\0');
            if (!saved) {
                passwordField.setText("");
                confirmPasswordField.setText("");
                saveButton.setEnabled(true);
            }
        }
    }
}
