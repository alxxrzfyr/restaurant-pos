package com.restaurant.pos.ui.login;

import com.restaurant.pos.AppContext;
import com.restaurant.pos.exception.AccountLockedException;
import com.restaurant.pos.exception.AuthenticationException;
import com.restaurant.pos.model.Role;
import com.restaurant.pos.model.User;
import com.restaurant.pos.ui.admin.AdminMainFrame;
import com.restaurant.pos.ui.cashier.CashierMainFrame;
import com.restaurant.pos.ui.components.InputFilters;
import com.restaurant.pos.ui.components.SquirclePanel;
import com.restaurant.pos.ui.theme.AppTheme;
import com.restaurant.pos.ui.theme.Icons;
import net.miginfocom.swing.MigLayout;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextField;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import java.awt.Color;
import java.awt.Cursor;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;

public final class LoginFrame extends JFrame {

    private static final DateTimeFormatter LOCK_TIME_FORMAT =
            DateTimeFormatter.ofPattern("h:mm a").withZone(ZoneId.systemDefault());

    private final AppContext context;
    private final JTextField usernameField = new JTextField(20);
    private final JPasswordField passwordField = new JPasswordField(20);
    private final JLabel errorLabel = new JLabel("", SwingConstants.CENTER);
    private final JButton loginButton = new JButton("Sign in");

    public LoginFrame(AppContext context) {
        super("Restaurant POS - Sign in");
        this.context = context;

        InputFilters.maxLength(usernameField, 50);
        InputFilters.maxLength(passwordField, 128);

        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setContentPane(buildContent());
        getRootPane().setDefaultButton(loginButton);
        pack();
        setLocationRelativeTo(null);
        setResizable(false);
    }

    private JPanel buildContent() {
        JPanel container = new JPanel(new MigLayout("insets 16, fill", "[center]", "[center]"));
        container.setBackground(AppTheme.BACKGROUND);

        JPanel card = new SquirclePanel(new MigLayout(
                "insets 20 24, wrap 1, fillx, gapy 0, hidemode 3", "[300!, fill]"));

        JLabel title = new JLabel(context.config().appName(), SwingConstants.CENTER);
        title.setFont(AppTheme.titleFont(18));
        title.setForeground(AppTheme.TEXT_PRIMARY);
        card.add(title, "growx, gapbottom 4");

        JLabel subtitle = new JLabel("Sign in with your staff account.", SwingConstants.CENTER);
        subtitle.setFont(AppTheme.captionFont());
        subtitle.setForeground(AppTheme.TEXT_SECONDARY);
        card.add(subtitle, "growx, gapbottom 14");

        JLabel userLabel = new JLabel("Username");
        userLabel.setFont(AppTheme.titleFont(11));
        userLabel.setForeground(AppTheme.TEXT_SECONDARY);
        userLabel.setLabelFor(usernameField);
        card.add(userLabel, "gapbottom 4");

        usernameField.setFont(AppTheme.mediumFont(13));
        card.add(usernameField, "growx, h 36!, gapbottom 10");

        JLabel passLabel = new JLabel("Password");
        passLabel.setFont(AppTheme.titleFont(11));
        passLabel.setForeground(AppTheme.TEXT_SECONDARY);
        passLabel.setLabelFor(passwordField);
        card.add(passLabel, "gapbottom 4");

        passwordField.setFont(AppTheme.mediumFont(13));
        card.add(passwordField, "growx, h 36!, gapbottom 6");

        JCheckBox showPassword = new JCheckBox("Show password");
        showPassword.setFont(AppTheme.captionFont());
        showPassword.setForeground(AppTheme.TEXT_SECONDARY);
        showPassword.setOpaque(false);
        showPassword.setFocusPainted(false);
        showPassword.addActionListener(e ->
                passwordField.setEchoChar(showPassword.isSelected() ? (char) 0 : '\u2022'));
        card.add(showPassword, "gapbottom 10");

        errorLabel.setForeground(AppTheme.DANGER);
        errorLabel.setFont(AppTheme.captionFont());
        errorLabel.setVisible(false);
        card.add(errorLabel, "growx, gapbottom 8");

        loginButton.setFont(AppTheme.titleFont(AppTheme.FONT_SIZE_BODY));
        loginButton.setIcon(Icons.key(Color.WHITE, 14));
        loginButton.setIconTextGap(8);
        loginButton.setBackground(AppTheme.PRIMARY);
        loginButton.setForeground(Color.WHITE);
        loginButton.setFocusPainted(false);
        loginButton.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        loginButton.setBorder(BorderFactory.createEmptyBorder(9, 16, 9, 16));
        loginButton.addActionListener(e -> attemptLogin());
        card.add(loginButton, "growx, h 40!");

        container.add(card);
        return container;
    }

    private void attemptLogin() {
        errorLabel.setText("");
        errorLabel.setVisible(false);
        String username = usernameField.getText().trim();
        char[] password = passwordField.getPassword();

        if (username.isEmpty() || password.length == 0) {
            Arrays.fill(password, '\0');
            showError("Enter your username and password.");
            return;
        }

        try {
            User user = context.authService().login(username, password);
            if (user.requiresPasswordChange()) {
                ForcePasswordChangeDialog dialog = new ForcePasswordChangeDialog(this, context, user);
                dialog.setVisible(true);
                if (!dialog.isChanged()) {
                    context.authService().logout(user);
                    return;
                }
                long tempUserId = user.id();
                user = context.userService().findAll().stream().filter(u -> u.id().equals(tempUserId)).findFirst().orElse(user);
            }
            openMainFrame(user);
        } catch (AccountLockedException ex) {
            showError(lockoutMessage(ex));
        } catch (AuthenticationException ex) {
            showError(InputFilters.safeErrorMessage(ex, "Invalid username or password."));
        } catch (RuntimeException ex) {
            showError(InputFilters.safeErrorMessage(ex, "Unable to sign in. Please try again."));
        } finally {
            Arrays.fill(password, '\0');
            passwordField.setText("");
        }
    }

    private void showError(String message) {
        errorLabel.setText(message);
        errorLabel.setVisible(true);
        pack();
    }

    private String lockoutMessage(AccountLockedException ex) {
        if (ex.lockedUntil() == null) {
            return ex.getMessage();
        }
        return "Account is locked until " + LOCK_TIME_FORMAT.format(ex.lockedUntil()) + ".";
    }

    private void openMainFrame(User user) {
        dispose();
        SwingUtilities.invokeLater(() -> {
            if (user.role() == Role.ADMINISTRATOR) {
                new AdminMainFrame(context, user).setVisible(true);
            } else {
                new CashierMainFrame(context, user).setVisible(true);
            }
        });
    }
}
