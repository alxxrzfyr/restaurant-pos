package com.restaurant.pos.ui.order;

import com.restaurant.pos.AppContext;
import com.restaurant.pos.model.BusinessSettings;
import com.restaurant.pos.model.CheckoutResult;
import com.restaurant.pos.model.Order;
import com.restaurant.pos.model.Payment;
import com.restaurant.pos.service.ReceiptFormatter;
import com.restaurant.pos.ui.components.InputFilters;
import com.restaurant.pos.ui.theme.AppTheme;
import com.restaurant.pos.ui.theme.Icons;
import com.restaurant.pos.util.PdfTextSanitizer;
import net.miginfocom.swing.MigLayout;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;

import javax.print.PrintService;
import javax.print.PrintServiceLookup;
import javax.swing.BorderFactory;
import javax.swing.JDialog;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.Color;
import java.awt.Font;
import java.awt.Frame;
import java.awt.Insets;
import java.awt.print.PrinterException;
import java.io.File;
import java.io.IOException;

public final class ReceiptDialog extends JDialog {

    private final AppContext context;
    private final Order order;
    private final Payment payment;

    private final JTextArea receiptArea = new JTextArea(24, ReceiptFormatter.RECEIPT_WIDTH);

    public ReceiptDialog(Frame owner, AppContext context, CheckoutResult result) {
        this(owner, context, result.order(), result.payment());
    }

    public ReceiptDialog(Frame owner, AppContext context, Order order, Payment payment) {
        super(owner, "Receipt for order #" + order.orderNumber(), true);
        this.context = context;
        this.order = order;
        this.payment = payment;

        setContentPane(buildContent());
        InputFilters.bindEscapeToDispose(this);
        pack();
        setLocationRelativeTo(owner);
        setResizable(false);
    }

    private JPanel buildContent() {
        JPanel panel = new JPanel(new MigLayout("insets 20, wrap 1, fill", "[440!]"));
        panel.setBackground(AppTheme.CARD);

        JLabel title = new JLabel("Receipt for order #" + order.orderNumber());
        title.setFont(AppTheme.titleFont(AppTheme.FONT_SIZE_PAGE_TITLE));
        title.setForeground(AppTheme.TEXT_PRIMARY);
        panel.add(title, "gapbottom 12");

        receiptArea.setEditable(false);
        receiptArea.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));
        receiptArea.setBackground(Color.decode("#F8FAFC"));
        receiptArea.setForeground(AppTheme.TEXT_PRIMARY);
        receiptArea.setMargin(new Insets(16, 20, 16, 20));
        receiptArea.setText(buildReceiptText());
        receiptArea.setCaretPosition(0);

        JScrollPane scrollPane = new JScrollPane(receiptArea);
        scrollPane.setBorder(BorderFactory.createLineBorder(AppTheme.BORDER));
        panel.add(scrollPane, "grow, h 460!, gapbottom 16");

        JPanel buttonPanel = new JPanel(new MigLayout("insets 0", "[grow]8[grow]8[grow]"));
        buttonPanel.setOpaque(false);

        com.restaurant.pos.ui.components.SecondaryButton printBtn = new com.restaurant.pos.ui.components.SecondaryButton("Print", Icons.printer(AppTheme.TEXT_PRIMARY, 16));
        printBtn.addActionListener(e -> printReceipt());

        com.restaurant.pos.ui.components.SecondaryButton pdfBtn = new com.restaurant.pos.ui.components.SecondaryButton("Save PDF", Icons.download(AppTheme.TEXT_PRIMARY, 16));
        pdfBtn.addActionListener(e -> exportPdf());

        com.restaurant.pos.ui.components.PrimaryButton closeBtn = new com.restaurant.pos.ui.components.PrimaryButton("Done", Icons.check(Color.WHITE, 16));
        closeBtn.addActionListener(e -> dispose());

        buttonPanel.add(printBtn, "growx, h 40!");
        buttonPanel.add(pdfBtn, "growx, h 40!");
        buttonPanel.add(closeBtn, "growx, h 40!");
        panel.add(buttonPanel, "growx");

        return panel;
    }

    private String buildReceiptText() {
        BusinessSettings settings = context.settingsService().load();
        return ReceiptFormatter.formatReceipt(order, payment, settings);
    }

    private void printReceipt() {
        try {
            BusinessSettings settings = context.settingsService().load();
            PrintService matchingService = findPrintService(settings.printerName());
            if (matchingService != null) {
                receiptArea.print(null, null, true, matchingService, null, true);
            } else {
                receiptArea.print();
            }
        } catch (PrinterException ex) {
            JOptionPane.showMessageDialog(this,
                    "Could not print the receipt. " + InputFilters.safeErrorMessage(ex, "Printer error."),
                    "Could not print", JOptionPane.ERROR_MESSAGE);
        }
    }

    private static PrintService findPrintService(String printerName) {
        if (printerName == null || printerName.isBlank()) {
            return null;
        }
        String target = printerName.trim();
        PrintService[] services = PrintServiceLookup.lookupPrintServices(null, null);
        if (services == null) {
            return null;
        }
        for (PrintService service : services) {
            if (target.equalsIgnoreCase(service.getName())) {
                return service;
            }
        }
        return null;
    }

    private void exportPdf() {
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("Save receipt as PDF");
        chooser.setFileFilter(new FileNameExtensionFilter("PDF files", "pdf"));
        chooser.setSelectedFile(new File("receipt-" + order.orderNumber() + ".pdf"));

        if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) {
            return;
        }

        File file = chooser.getSelectedFile();
        if (!file.getName().toLowerCase().endsWith(".pdf")) {
            file = new File(file.getAbsolutePath() + ".pdf");
        }
        if (file.exists()) {
            int choice = JOptionPane.showConfirmDialog(this,
                    "File '" + file.getName() + "' already exists. Replace it?",
                    "Confirm overwrite",
                    JOptionPane.YES_NO_OPTION,
                    JOptionPane.WARNING_MESSAGE);
            if (choice != JOptionPane.YES_OPTION) {
                return;
            }
        }

        try {
            writePdf(file);
            JOptionPane.showMessageDialog(this, "PDF saved to:\n" + file.getAbsolutePath(),
                    "PDF saved", JOptionPane.INFORMATION_MESSAGE);
        } catch (IOException | IllegalArgumentException ex) {
            JOptionPane.showMessageDialog(this,
                    "Could not save the PDF. " + InputFilters.safeErrorMessage(ex, "Unexpected error."),
                    "Could not save PDF", JOptionPane.ERROR_MESSAGE);
        }
    }

    void writePdf(File file) throws IOException {
        writeReceiptPdf(buildReceiptText(), file);
    }

    public static void writeReceiptPdf(String receiptText, File file) throws IOException {
        PDType1Font fontRegular = new PDType1Font(Standard14Fonts.FontName.COURIER);
        PDType1Font fontBold = new PDType1Font(Standard14Fonts.FontName.COURIER_BOLD);

        try (PDDocument doc = new PDDocument()) {
            float margin = 70f;
            float leading = 14f;

            PDPage page = new PDPage(PDRectangle.A4);
            doc.addPage(page);
            float yStart = page.getMediaBox().getHeight() - margin;
            float y = yStart;

            PDPageContentStream cs = new PDPageContentStream(doc, page);
            try {
                cs.beginText();
                cs.setFont(fontBold, 10);
                cs.setLeading(leading);
                cs.newLineAtOffset(margin, yStart);

                String[] lines = (receiptText == null ? "" : receiptText).split("\\r?\\n");
                for (String line : lines) {
                    if (y < margin) {
                        cs.endText();
                        cs.close();
                        cs = null;

                        page = new PDPage(PDRectangle.A4);
                        doc.addPage(page);
                        yStart = page.getMediaBox().getHeight() - margin;
                        y = yStart;

                        cs = new PDPageContentStream(doc, page);
                        cs.beginText();
                        cs.setLeading(leading);
                        cs.newLineAtOffset(margin, yStart);
                    }

                    String safeLine = PdfTextSanitizer.sanitize(line);
                    if (safeLine.contains("TOTAL") || safeLine.contains("Order #") || safeLine.contains("===")) {
                        cs.setFont(fontBold, 10);
                    } else {
                        cs.setFont(fontRegular, 10);
                    }
                    cs.showText(safeLine);
                    cs.newLine();
                    y -= leading;
                }

                cs.endText();
            } finally {
                if (cs != null) {
                    cs.close();
                }
            }

            doc.save(file);
        }
    }
}
