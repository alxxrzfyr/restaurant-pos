package com.restaurant.pos.ui.admin;

import com.restaurant.pos.AppContext;
import com.restaurant.pos.model.Role;
import com.restaurant.pos.model.User;
import com.restaurant.pos.ui.components.InputFilters;
import com.restaurant.pos.ui.components.SquirclePanel;
import com.restaurant.pos.ui.components.StripedTableCellRenderer;
import com.restaurant.pos.ui.format.DisplayLabels;
import com.restaurant.pos.ui.theme.AppTheme;
import com.restaurant.pos.ui.theme.Icons;
import com.restaurant.pos.ui.theme.Squircle;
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
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;

public final class UserManagementPanel extends JPanel {

    private static final int ROW_HEIGHT = 38;
    private static final DateTimeFormatter LOCK_FORMAT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm").withZone(ZoneId.systemDefault());

    private final AppContext context;
    private final Consumer<User> onCurrentUserUpdated;
    private User currentUser;

    private final UserTableModel tableModel = new UserTableModel();
    private final JTable userTable = new JTable(tableModel);
    private final JLabel userCountLabel = new JLabel();

    private JButton editUserBtn;
    private JButton changeRoleBtn;
    private JButton resetPassBtn;
    private JButton toggleActiveBtn;

    public UserManagementPanel(AppContext context, User currentUser) {
        this(context, currentUser, null);
    }

    public UserManagementPanel(AppContext context, User currentUser, Consumer<User> onCurrentUserUpdated) {
        super(new BorderLayout(0, 16));
        this.context = context;
        this.currentUser = currentUser;
        this.onCurrentUserUpdated = onCurrentUserUpdated;

        setBackground(AppTheme.BACKGROUND);
        setBorder(BorderFactory.createEmptyBorder(20, 20, 20, 20));

        add(buildHeaderBar(), BorderLayout.NORTH);
        add(buildTablePane(), BorderLayout.CENTER);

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

        JLabel title = new JLabel("Staff accounts");
        title.setFont(AppTheme.titleFont(AppTheme.FONT_SIZE_PAGE_TITLE));
        title.setForeground(AppTheme.TEXT_PRIMARY);

        JLabel subtitle = new JLabel("Manage sign-in details and access for cashiers and administrators");
        subtitle.setFont(AppTheme.captionFont());
        subtitle.setForeground(AppTheme.TEXT_SECONDARY);

        titleBox.add(title);
        titleBox.add(subtitle);
        header.add(titleBox, "growx");

        JButton addUserBtn = createButton("Add staff account", Icons.userPlus(Color.WHITE, 14), true);
        addUserBtn.addActionListener(e -> onAddUser());
        header.add(addUserBtn, "h 38!");

        return header;
    }

    private JButton createButton(String text, javax.swing.Icon icon, boolean primary) {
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
            button.setBorder(BorderFactory.createEmptyBorder(8, 18, 8, 18));
        } else {
            button.setBackground(AppTheme.CARD);
            button.setForeground(AppTheme.TEXT_PRIMARY);
            button.setBorder(BorderFactory.createEmptyBorder(7, 16, 7, 16));
        }
        return button;
    }

    private JPanel buildTablePane() {
        JPanel container = new SquirclePanel(new BorderLayout(0, 12));
        container.setBackground(AppTheme.CARD);
        container.setBorder(BorderFactory.createCompoundBorder(
                Squircle.border(AppTheme.BORDER, Squircle.PANEL_RADIUS),
                BorderFactory.createEmptyBorder(16, 18, 16, 18)));

        JPanel tableHeaderBar = new JPanel(new MigLayout("insets 0, fillx", "[grow][]"));
        tableHeaderBar.setOpaque(false);

        JPanel countBox = new JPanel(new MigLayout("insets 0, wrap 1, gapy 2"));
        countBox.setOpaque(false);
        JLabel sectionTitle = new JLabel("Staff");
        sectionTitle.setFont(AppTheme.titleFont(AppTheme.FONT_SIZE_SECTION_HEADER));
        sectionTitle.setForeground(AppTheme.TEXT_PRIMARY);
        userCountLabel.setFont(AppTheme.captionFont());
        userCountLabel.setForeground(AppTheme.TEXT_MUTED);
        countBox.add(sectionTitle);
        countBox.add(userCountLabel);
        tableHeaderBar.add(countBox, "growx");

        JPanel toolbar = new JPanel(new MigLayout("insets 0", "[]8[]8[]8[]"));
        toolbar.setOpaque(false);

        editUserBtn = createButton("Edit account", Icons.edit(AppTheme.TEXT_PRIMARY, 14), false);
        editUserBtn.addActionListener(e -> onEditUser());

        changeRoleBtn = createButton("Change role", Icons.shield(AppTheme.TEXT_PRIMARY, 14), false);
        changeRoleBtn.addActionListener(e -> onChangeRole());

        resetPassBtn = createButton("Reset password", Icons.key(AppTheme.TEXT_PRIMARY, 14), false);
        resetPassBtn.addActionListener(e -> onResetPassword());

        toggleActiveBtn = createButton("Change access", Icons.toggleOn(AppTheme.TEXT_PRIMARY, 14), false);
        toggleActiveBtn.addActionListener(e -> onToggleActive());

        toolbar.add(editUserBtn, "h 36!");
        toolbar.add(changeRoleBtn, "h 36!");
        toolbar.add(resetPassBtn, "h 36!");
        toolbar.add(toggleActiveBtn, "h 36!");

        tableHeaderBar.add(toolbar, "align right");
        container.add(tableHeaderBar, BorderLayout.NORTH);

        userTable.setRowHeight(ROW_HEIGHT);
        userTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        userTable.getTableHeader().setFont(AppTheme.titleFont(AppTheme.FONT_SIZE_TABLE_HEADER));
        userTable.setFont(AppTheme.bodyFont());
        StripedTableCellRenderer.apply(userTable);
        userTable.getColumnModel().getColumn(5).setCellRenderer(new RoundedPillUserStatusRenderer());
        userTable.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                updateActionStates();
            }
        });

        userTable.getColumnModel().getColumn(0).setPreferredWidth(45);
        userTable.getColumnModel().getColumn(1).setPreferredWidth(140);
        userTable.getColumnModel().getColumn(2).setPreferredWidth(180);
        userTable.getColumnModel().getColumn(3).setPreferredWidth(120);
        userTable.getColumnModel().getColumn(4).setPreferredWidth(70);
        userTable.getColumnModel().getColumn(5).setPreferredWidth(110);
        userTable.getColumnModel().getColumn(6).setPreferredWidth(110);
        userTable.getColumnModel().getColumn(7).setPreferredWidth(140);

        userTable.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override
            public void mouseClicked(java.awt.event.MouseEvent e) {
                if (e.getClickCount() == 2 && userTable.getSelectedRow() >= 0) {
                    onEditUser();
                }
            }
        });

        container.add(new JScrollPane(userTable), BorderLayout.CENTER);
        return container;
    }

    private void loadData() {
        int prevRow = userTable.getSelectedRow();
        Long selectedUserId = prevRow >= 0 && prevRow < tableModel.getRowCount()
                ? tableModel.getUserAt(prevRow).id()
                : null;

        List<User> users = context.userService().findAll();
        tableModel.setUsers(users);
        long activeCount = users.stream().filter(User::active).count();
        userCountLabel.setText((users.size() == 1 ? "1 account" : users.size() + " accounts") + " (" + activeCount + " active)");

        if (selectedUserId != null) {
            for (int i = 0; i < tableModel.getRowCount(); i++) {
                if (Objects.equals(tableModel.getUserAt(i).id(), selectedUserId)) {
                    userTable.setRowSelectionInterval(i, i);
                    break;
                }
            }
        }
        updateActionStates();
    }

    private void updateActionStates() {
        int row = userTable.getSelectedRow();
        boolean hasSelection = row >= 0 && row < tableModel.getRowCount();
        editUserBtn.setEnabled(hasSelection);
        resetPassBtn.setEnabled(hasSelection);
        boolean isSelf = hasSelection && Objects.equals(tableModel.getUserAt(row).id(), currentUser.id());
        changeRoleBtn.setEnabled(hasSelection && !isSelf);
        toggleActiveBtn.setEnabled(hasSelection && !isSelf);
    }

    private Frame getParentFrame() {
        return (Frame) SwingUtilities.getWindowAncestor(this);
    }

    private void onAddUser() {
        UserDialog dialog = new UserDialog(getParentFrame(), context, currentUser);
        dialog.setVisible(true);
        if (dialog.isSaved() || dialog.hasMutations()) {
            loadData();
        }
    }

    private void onEditUser() {
        int selectedRow = userTable.getSelectedRow();
        if (selectedRow < 0) {
            JOptionPane.showMessageDialog(this, "Select an account to edit.", "Select a staff account", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        User targetUser = tableModel.getUserAt(selectedRow);
        UserDialog dialog = new UserDialog(getParentFrame(), context, currentUser, targetUser);
        dialog.setVisible(true);
        if (dialog.isSaved() || dialog.hasMutations()) {
            loadData();
            if (Objects.equals(targetUser.id(), currentUser.id())) {
                for (int i = 0; i < tableModel.getRowCount(); i++) {
                    User candidate = tableModel.getUserAt(i);
                    if (Objects.equals(candidate.id(), currentUser.id())) {
                        this.currentUser = candidate;
                        if (onCurrentUserUpdated != null) {
                            onCurrentUserUpdated.accept(candidate);
                        }
                        break;
                    }
                }
            }
        }
    }

    private void onToggleActive() {
        int selectedRow = userTable.getSelectedRow();
        if (selectedRow < 0) {
            JOptionPane.showMessageDialog(this, "Select an account to change its sign-in access.", "Select a staff account", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        User targetUser = tableModel.getUserAt(selectedRow);

        if (targetUser.id().equals(currentUser.id())) {
            JOptionPane.showMessageDialog(this, "You cannot turn off sign-in for your own account.", "Action not allowed", JOptionPane.WARNING_MESSAGE);
            return;
        }

        boolean newActiveState = !targetUser.active();
        String action = newActiveState ? "Allow sign-in" : "Block sign-in";
        String message = targetUser.username() + (newActiveState ? " will be able to sign in again."
                : " will no longer be able to sign in.");
        String[] choices = {action, "Cancel"};
        int choice = JOptionPane.showOptionDialog(this, message, "Change sign-in access",
                JOptionPane.DEFAULT_OPTION, JOptionPane.QUESTION_MESSAGE, null, choices, choices[1]);

        if (choice == 0) {
            try {
                context.userService().setActive(targetUser.id(), newActiveState, currentUser.id(), currentUser.username());
                loadData();
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(this,
                        "Error updating status: " + InputFilters.safeErrorMessage(ex, "Unexpected error."),
                        "Error", JOptionPane.ERROR_MESSAGE);
            }
        }
    }

    private void onResetPassword() {
        int selectedRow = userTable.getSelectedRow();
        if (selectedRow < 0) {
            JOptionPane.showMessageDialog(this, "Select an account to reset its password.", "Select a staff account", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        User targetUser = tableModel.getUserAt(selectedRow);
        ResetPasswordDialog dialog = new ResetPasswordDialog(getParentFrame(), context, currentUser, targetUser);
        dialog.setVisible(true);
        if (dialog.isSaved()) {
            JOptionPane.showMessageDialog(this, "Password for '" + targetUser.username() + "' has been reset.", "Password reset", JOptionPane.INFORMATION_MESSAGE);
            loadData();
        }
    }

    private void onChangeRole() {
        int selectedRow = userTable.getSelectedRow();
        if (selectedRow < 0) {
            JOptionPane.showMessageDialog(this, "Select an account to change its role.", "Select a staff account", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        User targetUser = tableModel.getUserAt(selectedRow);

        if (targetUser.id() != null && targetUser.id().equals(currentUser.id())) {
            JOptionPane.showMessageDialog(this, "You cannot change your own role.", "Action not allowed", JOptionPane.WARNING_MESSAGE);
            return;
        }

        Role[] roles = Role.values();
        String[] roleNames = java.util.Arrays.stream(roles).map(DisplayLabels::role).toArray(String[]::new);
        Object selected = JOptionPane.showInputDialog(this,
                "Choose a role for " + targetUser.username() + ".",
                "Change role",
                JOptionPane.QUESTION_MESSAGE,
                null,
                roleNames,
                DisplayLabels.role(targetUser.role()));
        int roleIndex = java.util.Arrays.asList(roleNames).indexOf(selected);
        Role newRole = roleIndex >= 0 ? roles[roleIndex] : null;

        if (newRole != null && newRole != targetUser.role()) {
            try {
                context.userService().changeRole(targetUser.id(), newRole, currentUser.id(), currentUser.username());
                loadData();
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(this,
                        "Error changing role: " + InputFilters.safeErrorMessage(ex, "Unexpected error."),
                        "Error", JOptionPane.ERROR_MESSAGE);
            }
        }
    }

    private static final class UserTableModel extends AbstractTableModel {
        private static final String[] COLUMNS = {"ID", "Username", "Staff name", "Role", "Photo", "Sign-in access", "Failed attempts", "Locked until"};
        private List<User> users = new ArrayList<>();

        void setUsers(List<User> users) {
            this.users = new ArrayList<>(users);
            fireTableDataChanged();
        }

        User getUserAt(int row) {
            return users.get(row);
        }

        @Override
        public int getRowCount() { return users.size(); }
        @Override
        public int getColumnCount() { return COLUMNS.length; }
        @Override
        public String getColumnName(int column) { return COLUMNS[column]; }
        @Override
        public Object getValueAt(int rowIndex, int columnIndex) {
            User u = users.get(rowIndex);
            Instant now = Instant.now();
            return switch (columnIndex) {
                case 0 -> u.id();
                case 1 -> u.username();
                case 2 -> u.displayName();
                case 3 -> DisplayLabels.role(u.role());
                case 4 -> u.photoPath() != null ? "Yes" : "No";
                case 5 -> u.active() ? "Active" : "Disabled";
                case 6 -> u.failedLoginAttempts();
                case 7 -> u.isCurrentlyLocked(now) ? LOCK_FORMAT.format(u.lockedUntil()) : "-";
                default -> "";
            };
        }
    }

    private static final class RoundedPillUserStatusRenderer extends DefaultTableCellRenderer {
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

            if ("Active".equalsIgnoreCase(currentStatus)) {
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
            int pillW = 74;
            int pillH = 22;
            int x = (w - pillW) / 2;
            int y = (h - pillH) / 2;

            if ("Active".equalsIgnoreCase(currentStatus)) {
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
