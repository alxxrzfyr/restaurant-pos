package com.restaurant.pos.ui.admin;

import com.restaurant.pos.AppContext;
import com.restaurant.pos.exception.AuthenticationException;
import com.restaurant.pos.exception.DuplicateUsernameException;
import com.restaurant.pos.exception.ValidationException;
import com.restaurant.pos.model.Role;
import com.restaurant.pos.model.User;
import com.restaurant.pos.ui.components.InputFilters;
import com.restaurant.pos.ui.format.DisplayLabels;
import com.restaurant.pos.ui.theme.AppTheme;
import com.restaurant.pos.ui.theme.Icons;
import com.restaurant.pos.util.ImageStorage;
import com.restaurant.pos.validation.Validator;
import net.miginfocom.swing.MigLayout;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextField;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Frame;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;

final class UserDialog extends JDialog {

    private final AppContext context;
    private final User currentUser;
    private final User targetUser;

    private final JTextField usernameField = new JTextField(20);
    private final JTextField displayNameField = new JTextField(20);
    private final JPasswordField passwordField = new JPasswordField(20);
    private final JPasswordField confirmPasswordField = new JPasswordField(20);
    private final JComboBox<Role> roleComboBox = new JComboBox<>(Role.values());
    private final JPasswordField adminPasswordField = new JPasswordField(20);

    private final JLabel photoPathLabel = new JLabel("No photo selected");
    private final JButton removePhotoBtn = new JButton("Remove");
    private final JLabel errorLabel = new JLabel(" ");
    private final JButton saveButton;

    private File pendingPhotoFile = null;
    private String selectedPhotoPath = null;
    private boolean saved = false;
    private boolean anyMutation = false;

    UserDialog(Frame owner, AppContext context, User currentUser) {
        this(owner, context, currentUser, null);
    }

    UserDialog(Frame owner, AppContext context, User currentUser, User targetUser) {
        super(owner, targetUser == null ? "Add staff account" : "Edit staff account", true);
        this.context = context;
        this.currentUser = currentUser;
        this.targetUser = targetUser;
        this.saveButton = new JButton(targetUser == null ? "Add account" : "Save changes");

        if (targetUser != null) {
            this.selectedPhotoPath = targetUser.photoPath();
            this.usernameField.setText(targetUser.username());
            this.usernameField.setEnabled(false);
            this.displayNameField.setText(targetUser.displayName());
            this.roleComboBox.setSelectedItem(targetUser.role());
            if (targetUser.id() != null && targetUser.id().equals(currentUser.id())) {
                this.roleComboBox.setEnabled(false);
            }
            if (targetUser.photoPath() != null && !targetUser.photoPath().isBlank()) {
                this.photoPathLabel.setText(new File(targetUser.photoPath()).getName());
            }
        }

        InputFilters.username(usernameField, 50);
        InputFilters.maxLength(displayNameField, 100);
        InputFilters.maxLength(passwordField, 128);
        InputFilters.maxLength(confirmPasswordField, 128);
        InputFilters.maxLength(adminPasswordField, 128);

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

    boolean hasMutations() {
        return anyMutation;
    }

    private JPanel buildContent() {
        JPanel panel = new JPanel(new MigLayout("fillx, insets 24, wrap 2", "[right, 140!][grow,fill]"));
        panel.setBackground(AppTheme.CARD);

        JLabel titleLabel = new JLabel(targetUser == null ? "Add staff account" : "Edit staff account");
        titleLabel.setFont(AppTheme.titleFont(AppTheme.FONT_SIZE_SECTION_HEADER));
        titleLabel.setForeground(AppTheme.TEXT_PRIMARY);
        panel.add(titleLabel, "span 2, gapbottom 12");

        panel.add(createLabel("Username"));
        usernameField.setFont(AppTheme.bodyFont());
        panel.add(usernameField, "h 36!");

        panel.add(createLabel("Staff name"));
        displayNameField.setFont(AppTheme.bodyFont());
        panel.add(displayNameField, "h 36!");

        panel.add(createLabel(targetUser == null ? "Password" : "New password"));
        passwordField.setFont(AppTheme.bodyFont());
        panel.add(passwordField, "h 36!");

        panel.add(createLabel(targetUser == null ? "Re-enter password" : "Re-enter new password"));
        confirmPasswordField.setFont(AppTheme.bodyFont());
        panel.add(confirmPasswordField, "h 36!");

        if (targetUser != null) {
            JLabel pwdNote = new JLabel("Leave both password fields blank to keep the current password.");
            pwdNote.setFont(AppTheme.captionFont());
            pwdNote.setForeground(AppTheme.TEXT_MUTED);
            panel.add(pwdNote, "span 2, gapleft 140, gapbottom 4");
        }

        panel.add(createLabel("Role"));
        roleComboBox.setFont(AppTheme.bodyFont());
        var roleRenderer = roleComboBox.getRenderer();
        roleComboBox.setRenderer((list, role, index, selected, focused) -> {
            var view = roleRenderer.getListCellRendererComponent(list, role, index, selected, focused);
            if (view instanceof JLabel label && role != null) {
                label.setText(DisplayLabels.role(role));
            }
            return view;
        });
        panel.add(roleComboBox, "h 36!");

        panel.add(createLabel("Profile photo"));
        JPanel photoBox = new JPanel(new MigLayout("insets 0", "[][][]"));
        photoBox.setOpaque(false);

        JButton uploadBtn = new JButton("Choose photo");
        uploadBtn.setFont(AppTheme.bodyFont());
        uploadBtn.setIcon(Icons.camera(AppTheme.TEXT_PRIMARY, 14));
        uploadBtn.setIconTextGap(6);
        uploadBtn.setBackground(AppTheme.CARD);
        uploadBtn.setBorder(BorderFactory.createEmptyBorder(6, 14, 6, 14));
        uploadBtn.setFocusPainted(false);
        uploadBtn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        uploadBtn.addActionListener(e -> onChoosePhoto());
        photoBox.add(uploadBtn, "h 36!");

        removePhotoBtn.setFont(AppTheme.bodyFont());
        removePhotoBtn.setBackground(AppTheme.DANGER_BG);
        removePhotoBtn.setForeground(AppTheme.DANGER);
        removePhotoBtn.setBorder(BorderFactory.createEmptyBorder(6, 12, 6, 12));
        removePhotoBtn.setFocusPainted(false);
        removePhotoBtn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        removePhotoBtn.setVisible(selectedPhotoPath != null);
        removePhotoBtn.addActionListener(e -> {
            pendingPhotoFile = null;
            selectedPhotoPath = null;
            photoPathLabel.setText("No photo selected");
            removePhotoBtn.setVisible(false);
        });
        photoBox.add(removePhotoBtn, "h 36!, gapleft 6");

        photoPathLabel.setFont(AppTheme.captionFont());
        photoPathLabel.setForeground(AppTheme.TEXT_SECONDARY);
        photoBox.add(photoPathLabel, "gapleft 10");
        panel.add(photoBox);

        JLabel adminPassLabel = createLabel("Administrator password");
        adminPassLabel.setForeground(AppTheme.ACCENT);
        panel.add(adminPassLabel, "gaptop 8");

        adminPasswordField.setFont(AppTheme.bodyFont());
        panel.add(adminPasswordField, "h 36!, gaptop 8");

        JLabel adminNote = new JLabel("Enter your administrator password to confirm.");
        adminNote.setFont(AppTheme.captionFont());
        adminNote.setForeground(AppTheme.TEXT_MUTED);
        panel.add(adminNote, "span 2, gapleft 140, gapbottom 4");

        errorLabel.setFont(AppTheme.captionFont());
        errorLabel.setForeground(AppTheme.DANGER);
        panel.add(errorLabel, "span 2, gaptop 4, gapbottom 10");

        saveButton.setFont(AppTheme.titleFont(AppTheme.FONT_SIZE_BODY));
        saveButton.setIcon(Icons.check(Color.WHITE, 16));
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

    private JLabel createLabel(String text) {
        JLabel label = new JLabel(text);
        label.setFont(AppTheme.bodyFont());
        label.setForeground(AppTheme.TEXT_SECONDARY);
        return label;
    }

    private void onChoosePhoto() {
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("Select Profile Photo");
        chooser.setFileFilter(new FileNameExtensionFilter("Images (JPG, PNG, GIF)", "jpg", "jpeg", "png", "gif"));
        chooser.setAcceptAllFileFilterUsed(false);

        if (chooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
            File chosen = chooser.getSelectedFile();
            try {
                ImageStorage.readValidatedImage(chosen);
                pendingPhotoFile = chosen;
                selectedPhotoPath = null;
                photoPathLabel.setText(chosen.getName());
                removePhotoBtn.setVisible(true);
                errorLabel.setText(" ");
            } catch (IllegalArgumentException ex) {
                errorLabel.setText(InputFilters.safeErrorMessage(ex, "Could not read the selected photo."));
            }
        }
    }

    private void onSave() {
        saveButton.setEnabled(false);
        errorLabel.setText(" ");

        String username = usernameField.getText().trim();
        String displayName = displayNameField.getText().trim();
        char[] password = passwordField.getPassword();
        char[] confirm = confirmPasswordField.getPassword();
        char[] adminPassword = adminPasswordField.getPassword();
        String newlySavedPhotoPath = null;
        boolean photoReferencedInDb = false;

        try {
            if (targetUser == null) {
                Validator.requireValidUsername(username);
            }
            Validator.requireValidName(displayName, "Staff name");

            if (targetUser == null || password.length > 0) {
                Validator.requireValidPassword(password);
            }
            if (!Arrays.equals(password, confirm)) {
                errorLabel.setText("Passwords do not match.");
                return;
            }

            if (adminPassword.length == 0) {
                errorLabel.setText("Enter your administrator password to save changes.");
                return;
            }

            try {
                context.authService().verifyCurrentUserPassword(currentUser, adminPassword);
            } catch (AuthenticationException ex) {
                errorLabel.setText("Incorrect administrator password. Changes were not saved.");
                return;
            } catch (Exception ex) {
                errorLabel.setText(InputFilters.safeErrorMessage(ex, "Could not confirm your password."));
                return;
            }

            String photoPathToSave = selectedPhotoPath;
            if (pendingPhotoFile != null) {
                newlySavedPhotoPath = ImageStorage.saveProfilePhoto(pendingPhotoFile);
                photoPathToSave = newlySavedPhotoPath;
            }

            Role role = (Role) roleComboBox.getSelectedItem();

            if (targetUser == null) {
                context.userService().create(username, displayName, password, role, photoPathToSave,
                        currentUser.id(), currentUser.username());
                anyMutation = true;
                photoReferencedInDb = true;
            } else {
                if (role != targetUser.role()) {
                    context.userService().changeRole(targetUser.id(), role,
                            currentUser.id(), currentUser.username());
                    anyMutation = true;
                }
                context.userService().updateUser(targetUser.id(), displayName, photoPathToSave,
                        currentUser.id(), currentUser.username());
                anyMutation = true;
                photoReferencedInDb = true;
                if (password.length > 0) {
                    context.userService().resetPassword(targetUser.id(), password,
                            currentUser.id(), currentUser.username());
                    anyMutation = true;
                }
            }
            saved = true;
            dispose();
        } catch (ValidationException ex) {
            errorLabel.setText(InputFilters.safeErrorMessage(ex, "Please check the entered details."));
        } catch (DuplicateUsernameException ex) {
            errorLabel.setText("Username '" + username + "' is already taken.");
        } catch (Exception ex) {
            errorLabel.setText(InputFilters.safeErrorMessage(ex, "Could not save the staff account."));
        } finally {
            if (!photoReferencedInDb) {
                deleteQuietly(newlySavedPhotoPath);
            }
            Arrays.fill(password, '\0');
            Arrays.fill(confirm, '\0');
            Arrays.fill(adminPassword, '\0');
            if (!saved) {
                saveButton.setEnabled(true);
            }
        }
    }

    private static void deleteQuietly(String path) {
        if (path == null || path.isBlank()) {
            return;
        }
        try {
            Files.deleteIfExists(Path.of(path));
        } catch (IOException ignored) {
        }
    }
}
