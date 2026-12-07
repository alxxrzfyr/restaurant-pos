package com.restaurant.pos.ui.admin;

import com.restaurant.pos.AppContext;
import com.restaurant.pos.exception.ValidationException;
import com.restaurant.pos.model.BusinessSettings;
import com.restaurant.pos.model.User;
import com.restaurant.pos.ui.components.InputFilters;
import com.restaurant.pos.ui.components.SquirclePanel;
import com.restaurant.pos.ui.theme.AppTheme;
import com.restaurant.pos.ui.theme.Icons;
import com.restaurant.pos.ui.theme.Squircle;
import com.restaurant.pos.validation.Validator;
import net.miginfocom.swing.MigLayout;

import javax.print.PrintService;
import javax.print.PrintServiceLookup;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.io.File;
import java.math.BigDecimal;
import java.nio.file.Path;

public final class SettingsPanel extends JPanel {

    private static final String SYSTEM_DEFAULT_PRINTER = "System default printer";

    private final AppContext context;
    private final User currentUser;
    private final Runnable onRestoreCallback;

    private final JTextField businessNameField = new JTextField(20);
    private final JTextField branchNameField   = new JTextField(20);
    private final JTextField addressField      = new JTextField(20);
    private final JTextField phoneField        = new JTextField(20);
    private final JTextField tinField          = new JTextField(20);
    private final JTextField vatRegNoField     = new JTextField(20);
    private final JTextField birPermitNoField  = new JTextField(20);
    private final JTextField posSerialNoField  = new JTextField(20);
    private final JTextField machineNoField    = new JTextField(20);
    private final JTextField vatRateField      = new JTextField(10);

    private final JComboBox<String> printerTypeCombo = new JComboBox<>(new String[]{"Standard printer", "Thermal receipt printer"});
    private final JComboBox<String> availablePrintersCombo = new JComboBox<>();

    public SettingsPanel(AppContext context, User currentUser) {
        this(context, currentUser, null);
    }

    public SettingsPanel(AppContext context, User currentUser, Runnable onRestoreCallback) {
        super(new BorderLayout(0, 16));
        this.context = context;
        this.currentUser = currentUser;
        this.onRestoreCallback = onRestoreCallback;

        setBackground(AppTheme.BACKGROUND);
        setBorder(BorderFactory.createEmptyBorder(20, 20, 20, 20));

        add(buildHeaderBar(), BorderLayout.NORTH);
        add(buildMainContent(), BorderLayout.CENTER);

        populatePrinters();
        loadSettings();

        InputFilters.maxLength(businessNameField, 100);
        InputFilters.maxLength(branchNameField, 100);
        InputFilters.maxLength(addressField, 200);
        InputFilters.phone(phoneField, 30);
        InputFilters.maxLength(tinField, 50);
        InputFilters.maxLength(vatRegNoField, 50);
        InputFilters.maxLength(birPermitNoField, 50);
        InputFilters.maxLength(posSerialNoField, 50);
        InputFilters.maxLength(machineNoField, 50);
        InputFilters.decimal(vatRateField, 3, 2);
    }

    private JPanel buildHeaderBar() {
        JPanel header = new JPanel(new MigLayout("insets 0, fillx", "[grow][]"));
        header.setOpaque(false);

        JPanel titleBox = new JPanel(new MigLayout("insets 0, wrap 1, gapy 2"));
        titleBox.setOpaque(false);

        JLabel title = new JLabel("Settings");
        title.setFont(AppTheme.titleFont(AppTheme.FONT_SIZE_PAGE_TITLE));
        title.setForeground(AppTheme.TEXT_PRIMARY);

        JLabel subtitle = new JLabel("Business details, receipt printing, and backups");
        subtitle.setFont(AppTheme.captionFont());
        subtitle.setForeground(AppTheme.TEXT_SECONDARY);

        titleBox.add(title);
        titleBox.add(subtitle);
        header.add(titleBox, "growx");

        JButton saveBtn = new JButton("Save settings");
        saveBtn.setFont(AppTheme.titleFont(AppTheme.FONT_SIZE_BODY));
        saveBtn.setIcon(Icons.check(Color.WHITE, 16));
        saveBtn.setIconTextGap(8);
        saveBtn.setBackground(AppTheme.PRIMARY);
        saveBtn.setForeground(Color.WHITE);
        saveBtn.setFocusPainted(false);
        saveBtn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        saveBtn.setBorder(BorderFactory.createEmptyBorder(8, 20, 8, 20));
        saveBtn.addActionListener(e -> onSaveSettings());

        header.add(saveBtn, "h 38!");
        return header;
    }

    private JPanel buildMainContent() {
        JPanel container = new JPanel(new MigLayout("insets 0, fill", "[grow 55, fill]16[grow 45, fill]", "[fill]"));
        container.setOpaque(false);

        container.add(buildBusinessProfileCard(), "grow");
        container.add(buildRightColumn(), "grow");

        return container;
    }

    private JPanel buildBusinessProfileCard() {
        JPanel card = new SquirclePanel(new MigLayout("insets 16 18 16 18, fillx, wrap 2", "[grow, fill]14[grow, fill]", "[]12[]2[]10[]2[]10[]2[]10[]2[]10[]2[]10[]2[]"));
        card.setBackground(AppTheme.CARD);
        card.setBorder(BorderFactory.createCompoundBorder(
                Squircle.border(AppTheme.BORDER, Squircle.PANEL_RADIUS),
                BorderFactory.createEmptyBorder(0, 0, 0, 0)));

        JPanel cardHeader = new JPanel(new MigLayout("insets 0, wrap 1, gapy 2"));
        cardHeader.setOpaque(false);
        JLabel title = new JLabel("Business and tax details");
        title.setFont(AppTheme.titleFont(AppTheme.FONT_SIZE_SECTION_HEADER));
        title.setForeground(AppTheme.TEXT_PRIMARY);
        JLabel sub = new JLabel("Details printed on receipts");
        sub.setFont(AppTheme.captionFont());
        sub.setForeground(AppTheme.TEXT_MUTED);
        cardHeader.add(title);
        cardHeader.add(sub);
        card.add(cardHeader, "span 2, gapbottom 4");

        card.add(createFieldGroup("Restaurant name", businessNameField));
        card.add(createFieldGroup("Branch name (optional)", branchNameField));

        card.add(createFieldGroup("Restaurant address", addressField), "span 2");

        card.add(createFieldGroup("Phone number", phoneField));
        card.add(createFieldGroup("Tax ID (TIN)", tinField));

        card.add(createFieldGroup("VAT registration no.", vatRegNoField));
        card.add(createFieldGroup("BIR permit no.", birPermitNoField));

        card.add(createFieldGroup("POS serial no.", posSerialNoField));
        card.add(createFieldGroup("Machine ID (MIN)", machineNoField));

        card.add(createFieldGroup("VAT rate (%)", vatRateField));

        return card;
    }

    private JPanel buildRightColumn() {
        JPanel rightCol = new JPanel(new MigLayout("insets 0, fill, wrap 1", "[grow, fill]", "[grow, fill]16[grow, fill]"));
        rightCol.setOpaque(false);

        rightCol.add(buildPrinterCard(), "grow");
        rightCol.add(buildDatabaseCard(), "grow");

        return rightCol;
    }

    private JPanel buildPrinterCard() {
        JPanel card = new SquirclePanel(new MigLayout("insets 16 18 16 18, fillx, wrap 1", "[grow, fill]", "[]12[]2[]10[]2[]"));
        card.setBackground(AppTheme.CARD);
        card.setBorder(BorderFactory.createCompoundBorder(
                Squircle.border(AppTheme.BORDER, Squircle.PANEL_RADIUS),
                BorderFactory.createEmptyBorder(0, 0, 0, 0)));

        JPanel cardHeader = new JPanel(new MigLayout("insets 0, wrap 1, gapy 2"));
        cardHeader.setOpaque(false);
        JLabel title = new JLabel("Receipt printer");
        title.setFont(AppTheme.titleFont(AppTheme.FONT_SIZE_SECTION_HEADER));
        title.setForeground(AppTheme.TEXT_PRIMARY);
        JLabel sub = new JLabel("Choose a printer for receipts");
        sub.setFont(AppTheme.captionFont());
        sub.setForeground(AppTheme.TEXT_MUTED);
        cardHeader.add(title);
        cardHeader.add(sub);
        card.add(cardHeader, "gapbottom 4");

        card.add(createFieldGroup("Printer type", printerTypeCombo));
        card.add(createFieldGroup("Receipt printer", availablePrintersCombo));

        return card;
    }

    private JPanel buildDatabaseCard() {
        JPanel card = new SquirclePanel(new MigLayout("insets 16 18 16 18, fillx, wrap 1", "[grow, fill]", "[]12[]14[]"));
        card.setBackground(AppTheme.CARD);
        card.setBorder(BorderFactory.createCompoundBorder(
                Squircle.border(AppTheme.BORDER, Squircle.PANEL_RADIUS),
                BorderFactory.createEmptyBorder(0, 0, 0, 0)));

        JPanel cardHeader = new JPanel(new MigLayout("insets 0, wrap 1, gapy 2"));
        cardHeader.setOpaque(false);
        JLabel title = new JLabel("Data backups");
        title.setFont(AppTheme.titleFont(AppTheme.FONT_SIZE_SECTION_HEADER));
        title.setForeground(AppTheme.TEXT_PRIMARY);
        JLabel sub = new JLabel("Save a copy of your data or restore an earlier copy");
        sub.setFont(AppTheme.captionFont());
        sub.setForeground(AppTheme.TEXT_MUTED);
        cardHeader.add(title);
        cardHeader.add(sub);
        card.add(cardHeader, "gapbottom 4");

        JLabel desc = new JLabel("<html>Backups save sales, staff accounts, and menu data.<br>Backup files are stored locally.</html>");
        desc.setFont(AppTheme.bodyFont());
        desc.setForeground(AppTheme.TEXT_SECONDARY);
        card.add(desc, "gapbottom 4");

        JPanel actions = new JPanel(new MigLayout("insets 0", "[]10[]"));
        actions.setOpaque(false);

        JButton backupNowBtn = new JButton("Create backup");
        backupNowBtn.setFont(AppTheme.titleFont(AppTheme.FONT_SIZE_BODY));
        backupNowBtn.setIcon(Icons.database(AppTheme.TEXT_PRIMARY, 14));
        backupNowBtn.setIconTextGap(8);
        backupNowBtn.setBackground(AppTheme.CARD);
        backupNowBtn.setForeground(AppTheme.TEXT_PRIMARY);
        backupNowBtn.setBorder(BorderFactory.createEmptyBorder(8, 16, 8, 16));
        backupNowBtn.setFocusPainted(false);
        backupNowBtn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        backupNowBtn.addActionListener(e -> onBackupNow());

        JButton restoreBtn = new JButton("Restore from backup");
        restoreBtn.setFont(AppTheme.titleFont(AppTheme.FONT_SIZE_BODY));
        restoreBtn.setIcon(Icons.download(AppTheme.WARNING, 14));
        restoreBtn.setIconTextGap(8);
        restoreBtn.setBackground(AppTheme.WARNING_BG);
        restoreBtn.setForeground(AppTheme.WARNING);
        restoreBtn.setBorder(BorderFactory.createEmptyBorder(8, 16, 8, 16));
        restoreBtn.setFocusPainted(false);
        restoreBtn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        restoreBtn.addActionListener(e -> onRestore());

        actions.add(backupNowBtn, "h 38!");
        actions.add(restoreBtn, "h 38!");
        card.add(actions);

        return card;
    }

    private JPanel createFieldGroup(String labelText, javax.swing.JComponent input) {
        JPanel group = new JPanel(new MigLayout("insets 0, fillx, wrap 1", "[grow, fill]", "[]3[]"));
        group.setOpaque(false);

        JLabel label = new JLabel(labelText);
        label.setFont(AppTheme.titleFont(11));
        label.setForeground(AppTheme.TEXT_SECONDARY);
        group.add(label);

        input.setFont(AppTheme.bodyFont());
        group.add(input, "h 36!");

        return group;
    }

    private void loadSettings() {
        BusinessSettings settings = context.settingsService().load();
        businessNameField.setText(settings.businessName());
        branchNameField.setText(settings.branchName());
        addressField.setText(settings.address());
        phoneField.setText(settings.phone());
        tinField.setText(settings.tin());
        vatRegNoField.setText(settings.vatRegNo());
        birPermitNoField.setText(settings.birPermitNo());
        posSerialNoField.setText(settings.posSerialNo());
        machineNoField.setText(settings.machineNo());
        vatRateField.setText(settings.vatRatePercent().toPlainString());

        String printerType = settings.printerType();
        if (printerType != null && !printerType.isBlank()) {
            ensureComboContains(printerTypeCombo, printerType);
            printerTypeCombo.setSelectedItem(printerType);
        }

        String printerName = settings.printerName();
        if (printerName == null || printerName.isBlank()) {
            availablePrintersCombo.setSelectedItem(SYSTEM_DEFAULT_PRINTER);
        } else {
            ensureComboContains(availablePrintersCombo, printerName);
            availablePrintersCombo.setSelectedItem(printerName);
        }
    }

    private void populatePrinters() {
        availablePrintersCombo.removeAllItems();
        availablePrintersCombo.addItem(SYSTEM_DEFAULT_PRINTER);
        try {
            PrintService[] services = PrintServiceLookup.lookupPrintServices(null, null);
            if (services != null) {
                for (PrintService service : services) {
                    ensureComboContains(availablePrintersCombo, service.getName());
                }
            }
        } catch (Exception ignored) {
        }
    }

    private static void ensureComboContains(JComboBox<String> combo, String value) {
        for (int i = 0; i < combo.getItemCount(); i++) {
            if (value.equals(combo.getItemAt(i))) {
                return;
            }
        }
        combo.addItem(value);
    }

    private void onSaveSettings() {
        String name = businessNameField.getText().trim();
        String branchName = branchNameField.getText().trim();
        String address = addressField.getText().trim();
        String phone = phoneField.getText().trim();
        String tin = tinField.getText().trim();
        String vatRegNo = vatRegNoField.getText().trim();
        String birPermitNo = birPermitNoField.getText().trim();
        String posSerialNo = posSerialNoField.getText().trim();
        String machineNo = machineNoField.getText().trim();
        String vatStr = vatRateField.getText().trim();

        BigDecimal vatRate;
        try {
            Validator.requireValidName(name, "Restaurant name");
            Validator.requireOptionalText(branchName, "Branch name", 100);
            Validator.requireOptionalText(address, "Restaurant address", 200);
            Validator.requireOptionalPhone(phone);
            Validator.requireOptionalText(tin, "Tax ID (TIN)", 50);
            Validator.requireOptionalText(vatRegNo, "VAT registration no.", 50);
            Validator.requireOptionalText(birPermitNo, "BIR permit no.", 50);
            Validator.requireOptionalText(posSerialNo, "POS serial no.", 50);
            Validator.requireOptionalText(machineNo, "Machine ID (MIN)", 50);
            vatRate = Validator.parseVatRate(vatStr);
        } catch (ValidationException ex) {
            JOptionPane.showMessageDialog(this,
                    InputFilters.safeErrorMessage(ex, "Please check the entered settings."),
                    "Invalid settings", JOptionPane.ERROR_MESSAGE);
            return;
        }

        String selectedPrinterType = (String) printerTypeCombo.getSelectedItem();
        String selectedPrinter = (String) availablePrintersCombo.getSelectedItem();
        String printerName = (selectedPrinter == null || SYSTEM_DEFAULT_PRINTER.equals(selectedPrinter))
                ? ""
                : selectedPrinter;

        BusinessSettings updated = BusinessSettings.builder()
                .businessName(name)
                .branchName(branchName)
                .address(address)
                .phone(phone)
                .tin(tin)
                .vatRegNo(vatRegNo)
                .birPermitNo(birPermitNo)
                .posSerialNo(posSerialNo)
                .machineNo(machineNo)
                .vatRatePercent(vatRate)
                .printerType(selectedPrinterType)
                .printerName(printerName)
                .build();

        try {
            context.settingsService().save(updated, currentUser.id(), currentUser.username());
            JOptionPane.showMessageDialog(this, "Settings saved.", "Settings saved", JOptionPane.INFORMATION_MESSAGE);
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this,
                    "Could not save settings: " + InputFilters.safeErrorMessage(ex, "Unexpected error."),
                    "Save failed", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void onBackupNow() {
        try {
            Path backupPath = context.backupService().backupNow(currentUser.id(), currentUser.username());
            JOptionPane.showMessageDialog(this, "Backup saved to:\n" + backupPath.toAbsolutePath(),
                    "Backup saved", JOptionPane.INFORMATION_MESSAGE);
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this,
                    "Backup failed: " + InputFilters.safeErrorMessage(ex, "Unexpected error."),
                    "Backup failed", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void onRestore() {
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("Choose a backup file");
        chooser.setFileFilter(new FileNameExtensionFilter("Restaurant POS backup (*.db)", "db"));

        if (chooser.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) {
            return;
        }

        File backupFile = chooser.getSelectedFile();

        int confirm = JOptionPane.showConfirmDialog(this,
                "Restoring this backup replaces the current sales, menu, and staff data.\n" +
                "Changes made after the backup will be lost.\n\n" +
                "Restore this file?\n" + backupFile.getAbsolutePath(),
                "Restore data from backup",
                JOptionPane.YES_NO_OPTION,
                JOptionPane.WARNING_MESSAGE);

        if (confirm != JOptionPane.YES_OPTION) {
            return;
        }

        try {
            context.backupService().restore(backupFile.toPath(), currentUser.id(), currentUser.username());
            loadSettings();
            if (onRestoreCallback != null) {
                onRestoreCallback.run();
            }
            JOptionPane.showMessageDialog(this, "Data restored. The app will reload the saved settings.",
                    "Restore complete", JOptionPane.INFORMATION_MESSAGE);
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this,
                    "Restore failed: " + InputFilters.safeErrorMessage(ex, "Unexpected error."),
                    "Restore failed", JOptionPane.ERROR_MESSAGE);
        }
    }
}
