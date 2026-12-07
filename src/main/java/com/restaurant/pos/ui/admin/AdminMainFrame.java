package com.restaurant.pos.ui.admin;

import com.restaurant.pos.AppContext;
import com.restaurant.pos.model.User;
import com.restaurant.pos.ui.components.Sidebar;
import com.restaurant.pos.ui.login.LoginFrame;
import com.restaurant.pos.ui.login.PasswordLogoutDialog;
import com.restaurant.pos.ui.order.OrderHistoryPanel;
import com.restaurant.pos.ui.theme.AppTheme;

import javax.swing.AbstractAction;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import javax.swing.WindowConstants;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Dimension;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.util.Objects;

public final class AdminMainFrame extends JFrame {

    private static final String CARD_DASHBOARD = "DASHBOARD";
    private static final String CARD_ORDER_HISTORY = "ORDER_HISTORY";
    private static final String CARD_MENU = "MENU";
    private static final String CARD_REPORTS = "REPORTS";
    private static final String CARD_SETTINGS = "SETTINGS";
    private static final String CARD_USERS = "USERS";

    private final AppContext context;
    private User currentUser;

    private Sidebar sidebar;
    private DashboardPanel dashboardPanel;
    private OrderHistoryPanel orderHistoryPanel;
    private MenuManagementPanel menuManagementPanel;
    private ReportsPanel reportsPanel;
    private UserManagementPanel userManagementPanel;

    public AdminMainFrame(AppContext context, User currentUser) {
        super("Restaurant POS - Admin - " + currentUser.displayName());
        this.context = context;
        this.currentUser = currentUser;

        setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                JOptionPane.showMessageDialog(AdminMainFrame.this,
                        "Use Sign out in the sidebar to return to the sign-in screen.",
                        "Sign out to close", JOptionPane.WARNING_MESSAGE);
            }
        });

        setContentPane(buildContent());
        setMinimumSize(new Dimension(1024, 640));
        setSize(1280, 768);
        setLocationRelativeTo(null);
        setExtendedState(getExtendedState() | JFrame.MAXIMIZED_BOTH);
    }

    @Override
    public void setVisible(boolean visible) {
        if (visible) {
            setExtendedState(getExtendedState() | JFrame.MAXIMIZED_BOTH);
        }
        super.setVisible(visible);
        if (visible) {
            setExtendedState(getExtendedState() | JFrame.MAXIMIZED_BOTH);
        }
    }

    private JPanel buildContent() {
        JPanel content = new JPanel(new BorderLayout());
        content.setBackground(AppTheme.BACKGROUND);

        JPanel cards = new JPanel(new CardLayout());
        cards.setBackground(AppTheme.BACKGROUND);
        dashboardPanel = new DashboardPanel(context, currentUser);
        orderHistoryPanel = new OrderHistoryPanel(context, currentUser);
        menuManagementPanel = new MenuManagementPanel(context, currentUser);
        reportsPanel = new ReportsPanel(context);
        userManagementPanel = new UserManagementPanel(context, currentUser, this::onCurrentUserUpdated);

        cards.add(dashboardPanel, CARD_DASHBOARD);
        cards.add(orderHistoryPanel, CARD_ORDER_HISTORY);
        cards.add(menuManagementPanel, CARD_MENU);
        cards.add(reportsPanel, CARD_REPORTS);
        cards.add(new SettingsPanel(context, currentUser, () -> reloadPanelsAfterRestore(cards)), CARD_SETTINGS);
        cards.add(userManagementPanel, CARD_USERS);

        sidebar = new Sidebar(cards, (CardLayout) cards.getLayout());
        sidebar.addProfileCard(currentUser);
        sidebar.addSection("Workspace");
        sidebar.addItem(CARD_DASHBOARD,     "Dashboard");
        sidebar.addItem(CARD_ORDER_HISTORY, "Order history");
        sidebar.addItem(CARD_MENU,          "Menu");
        sidebar.addItem(CARD_REPORTS,       "Reports");
        sidebar.addSection("System");
        sidebar.addItem(CARD_SETTINGS,      "Settings");
        sidebar.addItem(CARD_USERS,         "Staff");
        sidebar.selectFirst();

        sidebar.setLogoutListener(e -> performPasswordProtectedLogout());

        setupKeyboardShortcuts(sidebar);

        content.add(sidebar, BorderLayout.WEST);
        content.add(cards, BorderLayout.CENTER);
        return content;
    }

    private void onCurrentUserUpdated(User updated) {
        if (updated != null && Objects.equals(updated.id(), currentUser.id())) {
            this.currentUser = updated;
            setTitle("Restaurant POS - Admin - " + updated.displayName());
            if (sidebar != null) {
                sidebar.buildProfileCard(updated);
            }
        }
    }

    private void setupKeyboardShortcuts(Sidebar sidebar) {
        JComponent root = getRootPane();
        var inputMap = root.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW);
        var actionMap = root.getActionMap();

        inputMap.put(KeyStroke.getKeyStroke(KeyEvent.VK_F1, 0), "NAV_DASHBOARD");
        actionMap.put("NAV_DASHBOARD", new AbstractAction() {
            @Override public void actionPerformed(ActionEvent e) { sidebar.selectFirst(); }
        });

        inputMap.put(KeyStroke.getKeyStroke(KeyEvent.VK_F3, 0), "OPEN_SEARCH");
        inputMap.put(KeyStroke.getKeyStroke(KeyEvent.VK_F, KeyEvent.CTRL_DOWN_MASK), "OPEN_SEARCH");
        actionMap.put("OPEN_SEARCH", new AbstractAction() {
            @Override public void actionPerformed(ActionEvent e) {
                new com.restaurant.pos.ui.order.SearchDialog(AdminMainFrame.this, context, currentUser).setVisible(true);
            }
        });
    }

    private void reloadPanelsAfterRestore(JPanel cards) {
        dashboardPanel.refresh();
        orderHistoryPanel.refresh();
        menuManagementPanel.refresh();
        reportsPanel.refresh();

        cards.remove(userManagementPanel);
        userManagementPanel = new UserManagementPanel(context, currentUser, this::onCurrentUserUpdated);
        cards.add(userManagementPanel, CARD_USERS);
        cards.revalidate();
        cards.repaint();
    }

    private void performPasswordProtectedLogout() {
        PasswordLogoutDialog dialog = new PasswordLogoutDialog(this, context, currentUser);
        dialog.setVisible(true);
        if (dialog.isAuthenticated()) {
            context.authService().logout(currentUser);
            dispose();
            SwingUtilities.invokeLater(() -> new LoginFrame(context).setVisible(true));
        }
    }
}
