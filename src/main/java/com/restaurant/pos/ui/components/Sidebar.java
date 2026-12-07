package com.restaurant.pos.ui.components;

import com.restaurant.pos.model.User;
import com.restaurant.pos.ui.format.DisplayLabels;
import com.restaurant.pos.ui.theme.AppTheme;
import com.restaurant.pos.ui.theme.Icons;
import com.restaurant.pos.ui.theme.Squircle;
import net.miginfocom.swing.MigLayout;

import javax.swing.BorderFactory;
import javax.swing.ButtonGroup;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Container;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.event.ActionListener;
import java.util.LinkedHashMap;
import java.util.Map;

public final class Sidebar extends JPanel {

    public static final int WIDTH = 236;

    private final Container contentContainer;
    private final CardLayout cardLayout;
    private final ButtonGroup navGroup = new ButtonGroup();
    private final Map<String, NavButton> buttonsByKey = new LinkedHashMap<>();

    private final JPanel navItemsPanel = new JPanel(new MigLayout("insets 6 0 6 0, wrap 1, fillx, gapy 2", "[grow, fill]"));
    private final LogoutNavButton logoutButton = new LogoutNavButton("Sign out");
    private final JPanel footer = new JPanel(new MigLayout("insets 8 0, wrap 1, fillx, gapy 0, hidemode 3", "[grow,fill]"));

    private JPanel profileCard;
    private boolean firstSectionAdded = false;

    public Sidebar(Container contentContainer, CardLayout cardLayout) {
        super(new BorderLayout(0, 0));
        this.contentContainer = contentContainer;
        this.cardLayout = cardLayout;

        setBackground(AppTheme.SIDEBAR);
        setBorder(BorderFactory.createMatteBorder(0, 0, 0, 1, AppTheme.SIDEBAR_SEPARATOR));
        setPreferredSize(new Dimension(WIDTH, 0));

        add(buildHeader(), BorderLayout.NORTH);

        navItemsPanel.setOpaque(false);
        add(navItemsPanel, BorderLayout.CENTER);

        footer.setOpaque(false);
        footer.setBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, AppTheme.SIDEBAR_SEPARATOR));
        footer.add(logoutButton, "growx, h 42!");
        add(footer, BorderLayout.SOUTH);
    }

    private JPanel buildHeader() {
        JPanel header = new JPanel(new MigLayout("insets 16 16 14 16, fillx, wrap 1", "[grow, fill]"));
        header.setOpaque(false);
        header.setBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, AppTheme.SIDEBAR_SEPARATOR));

        JLabel title = new JLabel("Restaurant POS");
        title.setFont(AppTheme.titleFont(AppTheme.FONT_SIZE_SECTION_HEADER));
        title.setForeground(AppTheme.SIDEBAR_TEXT);
        header.add(title, "growx, h 32!");
        return header;
    }

    public JPanel buildProfileCard(User user) {
        if (profileCard != null) {
            footer.remove(profileCard);
        }

        profileCard = new JPanel(new MigLayout("insets 4 16 6 16, fillx", "[]10[grow,fill]"));
        profileCard.setOpaque(false);

        ProfilePhotoPanel photoPanel = new ProfilePhotoPanel(user.photoPath(), user.displayName(), false);
        profileCard.add(photoPanel, "w 40!, h 40!");

        JPanel info = new JPanel(new MigLayout("insets 0, wrap 1, fillx, gapy 1", "[grow, fill]"));
        info.setOpaque(false);

        JLabel nameLabel = new JLabel(user.displayName());
        nameLabel.setFont(AppTheme.titleFont(13));
        nameLabel.setForeground(AppTheme.SIDEBAR_TEXT);

        JLabel roleLabel = new JLabel(DisplayLabels.role(user.role()));
        roleLabel.setFont(AppTheme.mediumFont(11));
        roleLabel.setForeground(AppTheme.SIDEBAR_MUTED);

        info.add(nameLabel);
        info.add(roleLabel);
        profileCard.add(info, "growx");

        footer.add(profileCard, "growx", 0);
        footer.revalidate();
        footer.repaint();

        return profileCard;
    }

    public void addProfileCard(User user) {
        buildProfileCard(user);
    }

    public void addSection(String title) {
        if (firstSectionAdded) {
            JPanel divider = new JPanel();
            divider.setBackground(AppTheme.SIDEBAR_SEPARATOR);
            navItemsPanel.add(divider, "growx, h 1!, gapleft 16, gapright 16, gaptop 10, gapbottom 4");
        }
        firstSectionAdded = true;

        JLabel sectionLabel = new JLabel(title);
        sectionLabel.setFont(AppTheme.titleFont(10));
        sectionLabel.setForeground(AppTheme.SIDEBAR_MUTED);
        sectionLabel.setBorder(BorderFactory.createEmptyBorder(6, 16, 4, 16));
        navItemsPanel.add(sectionLabel, "growx");
    }

    public NavButton addItem(String key, String label) {
        Icon inactiveIcon = resolveIcon(key, false);
        Icon activeIcon   = resolveIcon(key, true);
        NavButton button  = new NavButton(label, inactiveIcon, activeIcon);
        button.addActionListener(e -> cardLayout.show(contentContainer, key));
        navGroup.add(button);
        buttonsByKey.put(key, button);
        navItemsPanel.add(button, "growx");
        return button;
    }

    public void selectFirst() {
        buttonsByKey.values().stream().findFirst().ifPresent(button -> {
            button.setSelected(true);
            cardLayout.show(contentContainer, buttonsByKey.entrySet().iterator().next().getKey());
        });
    }

    public void setLogoutListener(ActionListener listener) {
        logoutButton.addActionListener(listener);
    }

    private Icon resolveIcon(String key, boolean active) {
        int size  = 18;
        Color col = active ? AppTheme.SIDEBAR : AppTheme.SIDEBAR_TEXT;
        return switch (key) {
            case "DASHBOARD"                    -> Icons.dashboard(col, size);
            case "NEW_ORDER"                    -> Icons.orders(col, size);
            case "ORDER_HISTORY"                -> Icons.fileText(col, size);
            case "MENU", "MENU_LOOKUP"          -> Icons.bookOpen(col, size);
            case "REPORTS"                      -> Icons.reports(col, size);
            case "SETTINGS"                     -> Icons.settings(col, size);
            case "USERS"                        -> Icons.users(col, size);
            default                             -> Icons.bookOpen(col, size);
        };
    }

    private static final class LogoutNavButton extends JButton {

        public LogoutNavButton(String label) {
            super(label);
            setIcon(Icons.logout(AppTheme.SIDEBAR_TEXT, 18));
            setForeground(AppTheme.SIDEBAR_TEXT);
            setIconTextGap(12);
            setHorizontalAlignment(SwingConstants.LEFT);
            setFont(AppTheme.mediumFont(13));
            setFocusPainted(false);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setPreferredSize(new Dimension(WIDTH, 42));
            setMaximumSize(new Dimension(Integer.MAX_VALUE, 42));
            setBorder(BorderFactory.createEmptyBorder(0, 20, 0, 16));
            setContentAreaFilled(false);
        }

        @Override
        protected void paintComponent(Graphics g) {
            if (hasFocus()) {
                Squircle.fill(g, 10, 2, getWidth() - 20, getHeight() - 4,
                        Squircle.CONTROL_RADIUS, AppTheme.SIDEBAR_FOCUS);
            }
            super.paintComponent(g);
        }
    }
}
