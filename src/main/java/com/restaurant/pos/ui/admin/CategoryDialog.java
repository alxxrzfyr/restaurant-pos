package com.restaurant.pos.ui.admin;

import com.restaurant.pos.AppContext;
import com.restaurant.pos.exception.ValidationException;
import com.restaurant.pos.model.Category;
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
import javax.swing.JSpinner;
import javax.swing.JTextField;
import javax.swing.SpinnerNumberModel;
import javax.swing.text.DefaultFormatter;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Frame;
import java.text.ParseException;

final class CategoryDialog extends JDialog {

    private final AppContext context;
    private final User currentUser;
    private final Category categoryToEdit;

    private final JTextField nameField = new JTextField(20);
    private final JSpinner displayOrderSpinner = new JSpinner(new SpinnerNumberModel(1, 0, 999, 1));
    private final JLabel errorLabel = new JLabel(" ");
    private final JButton saveButton = new JButton("Save category");

    private boolean saved = false;

    CategoryDialog(Frame owner, AppContext context, User currentUser, Category categoryToEdit) {
        super(owner, categoryToEdit == null ? "Add category" : "Edit category", true);
        this.context = context;
        this.currentUser = currentUser;
        this.categoryToEdit = categoryToEdit;

        if (categoryToEdit != null) {
            nameField.setText(categoryToEdit.name());
            displayOrderSpinner.setValue(categoryToEdit.displayOrder());
        }

        InputFilters.maxLength(nameField, 100);
        if (displayOrderSpinner.getEditor() instanceof JSpinner.NumberEditor editor
                && editor.getTextField().getFormatter() instanceof DefaultFormatter formatter) {
            formatter.setAllowsInvalid(false);
            formatter.setCommitsOnValidEdit(true);
        }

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
        JPanel panel = new JPanel(new MigLayout("fillx, insets 24, wrap 2", "[right, 120!][grow,fill]"));
        panel.setBackground(AppTheme.CARD);

        JLabel titleLabel = new JLabel(categoryToEdit == null ? "Add category" : "Edit category");
        titleLabel.setFont(AppTheme.titleFont(AppTheme.FONT_SIZE_SECTION_HEADER));
        titleLabel.setForeground(AppTheme.TEXT_PRIMARY);
        panel.add(titleLabel, "span 2, gapbottom 12");

        JLabel nameLabel = new JLabel("Category name");
        nameLabel.setFont(AppTheme.bodyFont());
        nameLabel.setForeground(AppTheme.TEXT_SECONDARY);
        panel.add(nameLabel);

        nameField.setFont(AppTheme.bodyFont());
        panel.add(nameField, "h 36!");

        JLabel orderLabel = new JLabel("Position in menu");
        orderLabel.setFont(AppTheme.bodyFont());
        orderLabel.setForeground(AppTheme.TEXT_SECONDARY);
        panel.add(orderLabel);

        displayOrderSpinner.setFont(AppTheme.bodyFont());
        panel.add(displayOrderSpinner, "h 36!");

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
        String name = nameField.getText().trim();

        try {
            Validator.requireValidName(name, "Category name");
            displayOrderSpinner.commitEdit();
            int displayOrder = ((Number) displayOrderSpinner.getValue()).intValue();
            if (categoryToEdit == null) {
                context.categoryService().create(name, displayOrder, currentUser.id(), currentUser.username());
            } else {
                Category updated = categoryToEdit.toBuilder()
                        .name(name)
                        .displayOrder(displayOrder)
                        .build();
                context.categoryService().update(updated, currentUser.id(), currentUser.username());
            }
            saved = true;
            dispose();
        } catch (ParseException ex) {
            errorLabel.setText("Enter a valid menu position (0 to 999).");
        } catch (ValidationException ex) {
            errorLabel.setText(InputFilters.safeErrorMessage(ex, "Invalid category name."));
        } catch (Exception ex) {
            errorLabel.setText(InputFilters.safeErrorMessage(ex, "Could not save the category."));
        } finally {
            if (!saved) {
                saveButton.setEnabled(true);
            }
        }
    }
}
