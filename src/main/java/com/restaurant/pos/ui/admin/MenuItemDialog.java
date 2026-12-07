package com.restaurant.pos.ui.admin;

import com.restaurant.pos.AppContext;
import com.restaurant.pos.exception.ValidationException;
import com.restaurant.pos.model.Category;
import com.restaurant.pos.model.MenuItem;
import com.restaurant.pos.model.Money;
import com.restaurant.pos.model.User;
import com.restaurant.pos.ui.components.InputFilters;
import com.restaurant.pos.ui.theme.AppTheme;
import com.restaurant.pos.ui.theme.Icons;
import com.restaurant.pos.util.ImageStorage;
import com.restaurant.pos.validation.Validator;
import net.miginfocom.swing.MigLayout;

import javax.imageio.ImageIO;
import javax.swing.BorderFactory;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Frame;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

final class MenuItemDialog extends JDialog {

    private final AppContext context;
    private final User currentUser;
    private final MenuItem itemToEdit;

    private final JTextField nameField = new JTextField(20);
    private final JComboBox<Category> categoryComboBox = new JComboBox<>();
    private final JTextField priceField = new JTextField(10);
    private final JTextField costField = new JTextField(10);
    private final JCheckBox availableCheckBox = new JCheckBox("Available for ordering", true);
    private final JLabel previewLabel = new JLabel();
    private final JLabel errorLabel = new JLabel(" ");
    private final JButton saveButton = new JButton("Save item");

    private File pendingImageFile = null;
    private String selectedImagePath = null;
    private boolean saved = false;

    MenuItemDialog(Frame owner, AppContext context, User currentUser, MenuItem itemToEdit) {
        super(owner, itemToEdit == null ? "Add menu item" : "Edit menu item", true);
        this.context = context;
        this.currentUser = currentUser;
        this.itemToEdit = itemToEdit;

        populateCategories();

        if (itemToEdit != null) {
            nameField.setText(itemToEdit.name());
            priceField.setText(itemToEdit.price().toPlainString());
            if (itemToEdit.cost() != null) {
                costField.setText(itemToEdit.cost().toPlainString());
            }
            availableCheckBox.setSelected(itemToEdit.available());
            selectCategoryById(itemToEdit.categoryId());
            if (itemToEdit.imagePath() != null) {
                setImagePath(itemToEdit.imagePath());
            }
        }

        InputFilters.maxLength(nameField, 100);
        InputFilters.decimal(priceField, 7, 2);
        InputFilters.decimal(costField, 7, 2);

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

    private void populateCategories() {
        List<Category> categories = context.categoryService().findAllOrdered();
        categoryComboBox.removeAllItems();
        for (Category category : categories) {
            categoryComboBox.addItem(category);
        }
    }

    private void selectCategoryById(Long categoryId) {
        for (int i = 0; i < categoryComboBox.getItemCount(); i++) {
            Category category = categoryComboBox.getItemAt(i);
            if (category != null && category.id().equals(categoryId)) {
                categoryComboBox.setSelectedIndex(i);
                return;
            }
        }
        categoryComboBox.setSelectedIndex(-1);
    }

    private void setImagePath(String path) {
        this.selectedImagePath = path;
        if (path != null && !path.isBlank()) {
            File f = new File(path);
            if (f.exists()) {
                try {
                    BufferedImage img = ImageIO.read(f);
                    if (img != null) {
                        BufferedImage scaled = ImageStorage.scaleCenterCrop(img, 48, 48);
                        previewLabel.setIcon(new ImageIcon(scaled));
                        return;
                    }
                } catch (IOException ignored) {
                }
            }
        }
        previewLabel.setIcon(null);
    }

    private JPanel buildContent() {
        JPanel panel = new JPanel(new MigLayout("fillx, insets 24, wrap 2", "[right, 140!][grow,fill]"));
        panel.setBackground(AppTheme.CARD);

        JLabel titleLabel = new JLabel(itemToEdit == null ? "Add menu item" : "Edit menu item");
        titleLabel.setFont(AppTheme.titleFont(AppTheme.FONT_SIZE_SECTION_HEADER));
        titleLabel.setForeground(AppTheme.TEXT_PRIMARY);
        panel.add(titleLabel, "span 2, gapbottom 12");

        JLabel nameLabel = new JLabel("Item name");
        nameLabel.setFont(AppTheme.bodyFont());
        nameLabel.setForeground(AppTheme.TEXT_SECONDARY);
        panel.add(nameLabel);

        nameField.setFont(AppTheme.bodyFont());
        panel.add(nameField, "h 36!");

        JLabel categoryLabel = new JLabel("Category");
        categoryLabel.setFont(AppTheme.bodyFont());
        categoryLabel.setForeground(AppTheme.TEXT_SECONDARY);
        panel.add(categoryLabel);

        categoryComboBox.setFont(AppTheme.bodyFont());
        panel.add(categoryComboBox, "h 36!");

        JLabel priceLabel = new JLabel("Selling price (₱)");
        priceLabel.setFont(AppTheme.bodyFont());
        priceLabel.setForeground(AppTheme.TEXT_SECONDARY);
        panel.add(priceLabel);

        priceField.setFont(AppTheme.bodyFont());
        panel.add(priceField, "h 36!");

        JLabel costLabel = new JLabel("Cost per item (₱, optional)");
        costLabel.setFont(AppTheme.bodyFont());
        costLabel.setForeground(AppTheme.TEXT_SECONDARY);
        panel.add(costLabel);

        costField.setFont(AppTheme.bodyFont());
        panel.add(costField, "h 36!");

        JLabel imageLabel = new JLabel("Item photo");
        imageLabel.setFont(AppTheme.bodyFont());
        imageLabel.setForeground(AppTheme.TEXT_SECONDARY);
        panel.add(imageLabel);

        JPanel imagePickerBox = new JPanel(new MigLayout("insets 0", "[][][]"));
        imagePickerBox.setOpaque(false);

        previewLabel.setPreferredSize(new Dimension(48, 48));
        previewLabel.setBorder(BorderFactory.createLineBorder(AppTheme.BORDER));
        imagePickerBox.add(previewLabel, "w 48!, h 48!");

        JButton browseBtn = new JButton("Choose photo");
        browseBtn.setFont(AppTheme.bodyFont());
        browseBtn.setIcon(Icons.camera(AppTheme.TEXT_PRIMARY, 14));
        browseBtn.setIconTextGap(6);
        browseBtn.setBackground(AppTheme.CARD);
        browseBtn.setBorder(BorderFactory.createEmptyBorder(7, 14, 7, 14));
        browseBtn.setFocusPainted(false);
        browseBtn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        browseBtn.addActionListener(e -> onChooseImage());
        imagePickerBox.add(browseBtn, "h 36!, gapleft 8");

        JButton clearImageBtn = new JButton("Remove");
        clearImageBtn.setFont(AppTheme.captionFont());
        clearImageBtn.setBackground(AppTheme.CARD);
        clearImageBtn.setBorder(BorderFactory.createEmptyBorder(7, 14, 7, 14));
        clearImageBtn.setFocusPainted(false);
        clearImageBtn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        clearImageBtn.addActionListener(e -> {
            pendingImageFile = null;
            setImagePath(null);
        });
        imagePickerBox.add(clearImageBtn, "h 36!, gapleft 4");

        panel.add(imagePickerBox);

        availableCheckBox.setFont(AppTheme.bodyFont());
        availableCheckBox.setOpaque(false);
        panel.add(availableCheckBox, "span 2, gaptop 4");

        errorLabel.setFont(AppTheme.captionFont());
        errorLabel.setForeground(AppTheme.DANGER);
        panel.add(errorLabel, "span 2, gaptop 4, gapbottom 10");

        saveButton.setFont(AppTheme.titleFont(AppTheme.FONT_SIZE_BODY));
        saveButton.setIcon(Icons.check(Color.WHITE, 16));
        saveButton.setIconTextGap(6);
        saveButton.setBackground(AppTheme.PRIMARY);
        saveButton.setForeground(Color.WHITE);
        saveButton.setFocusPainted(false);
        saveButton.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        saveButton.addActionListener(e -> onSave());

        JButton cancelButton = new JButton("Cancel");
        cancelButton.setFont(AppTheme.bodyFont());
        cancelButton.setBackground(AppTheme.CARD);
        cancelButton.setBorder(BorderFactory.createEmptyBorder(7, 14, 7, 14));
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

    private void onChooseImage() {
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("Choose item photo");
        chooser.setFileFilter(new FileNameExtensionFilter("Images (JPG, PNG, GIF)", "jpg", "jpeg", "png", "gif"));
        chooser.setAcceptAllFileFilterUsed(false);

        if (chooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
            File chosen = chooser.getSelectedFile();
            try {
                BufferedImage img = ImageStorage.readValidatedImage(chosen);
                BufferedImage scaled = ImageStorage.scaleCenterCrop(img, 48, 48);
                previewLabel.setIcon(new ImageIcon(scaled));
                pendingImageFile = chosen;
                selectedImagePath = null;
                errorLabel.setText(" ");
            } catch (IllegalArgumentException ex) {
                errorLabel.setText(InputFilters.safeErrorMessage(ex, "Could not load the selected photo."));
            }
        }
    }

    private void onSave() {
        saveButton.setEnabled(false);
        errorLabel.setText(" ");
        String name = nameField.getText().trim();
        Category selectedCategory = (Category) categoryComboBox.getSelectedItem();
        String priceStr = priceField.getText().trim();
        String costStr = costField.getText().trim();
        String newlySavedImagePath = null;

        try {
            Validator.requireValidName(name, "Item name");

            if (selectedCategory == null) {
                errorLabel.setText("Please select a category.");
                return;
            }

            Money price = Validator.parseMoney(priceStr, "Selling price", false);
            Money cost = costStr.isEmpty() ? null : Validator.parseMoney(costStr, "Cost price", true);

            String imagePathToSave = selectedImagePath;
            if (pendingImageFile != null) {
                newlySavedImagePath = ImageStorage.saveItemImage(pendingImageFile);
                imagePathToSave = newlySavedImagePath;
            }

            boolean available = availableCheckBox.isSelected();
            if (itemToEdit == null) {
                MenuItem item = MenuItem.builder()
                        .name(name)
                        .categoryId(selectedCategory.id())
                        .categoryName(selectedCategory.name())
                        .price(price)
                        .cost(cost)
                        .available(available)
                        .imagePath(imagePathToSave)
                        .build();
                context.menuService().create(item, currentUser.id(), currentUser.username());
            } else {
                MenuItem updated = itemToEdit.toBuilder()
                        .name(name)
                        .categoryId(selectedCategory.id())
                        .categoryName(selectedCategory.name())
                        .price(price)
                        .cost(cost)
                        .available(available)
                        .imagePath(imagePathToSave)
                        .build();
                context.menuService().update(updated, currentUser.id(), currentUser.username());
            }
            saved = true;
            dispose();
        } catch (ValidationException ex) {
            errorLabel.setText(InputFilters.safeErrorMessage(ex, "Please check the entered details."));
        } catch (Exception ex) {
            errorLabel.setText(InputFilters.safeErrorMessage(ex, "Could not save the item."));
        } finally {
            if (!saved) {
                deleteQuietly(newlySavedImagePath);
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
