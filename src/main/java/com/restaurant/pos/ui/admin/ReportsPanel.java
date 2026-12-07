package com.restaurant.pos.ui.admin;

import com.restaurant.pos.AppContext;
import com.restaurant.pos.model.Order;
import com.restaurant.pos.service.CashierSalesReport;
import com.restaurant.pos.service.SalesReport;
import com.restaurant.pos.service.TopSellingItem;
import com.restaurant.pos.ui.components.DatePickerButton;
import com.restaurant.pos.ui.components.InputFilters;
import com.restaurant.pos.ui.components.KpiCard;
import com.restaurant.pos.ui.components.SquirclePanel;
import com.restaurant.pos.ui.components.StripedTableCellRenderer;
import com.restaurant.pos.ui.theme.AppTheme;
import com.restaurant.pos.ui.theme.Icons;
import com.restaurant.pos.ui.theme.Squircle;
import com.restaurant.pos.util.MoneyFormatter;
import com.restaurant.pos.util.PdfTextSanitizer;
import com.restaurant.pos.validation.CsvSanitizer;
import net.miginfocom.swing.MigLayout;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVPrinter;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDFont;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.DataFormat;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.filechooser.FileNameExtensionFilter;
import javax.swing.table.AbstractTableModel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public final class ReportsPanel extends JPanel {

    private static final int ROW_HEIGHT = 38;
    private static final DateTimeFormatter DATETIME_FORMAT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm").withZone(ZoneId.systemDefault());

    private final AppContext context;

    private final DatePickerButton fromPicker = new DatePickerButton(LocalDate.now().with(TemporalAdjusters.firstDayOfMonth()));
    private final DatePickerButton toPicker   = new DatePickerButton(LocalDate.now());

    private final KpiCard grossCard  = new KpiCard("Gross sales",      Icons.reports(AppTheme.ACCENT, 16));
    private final KpiCard netCard    = new KpiCard("Net revenue",      Icons.trendingUp(AppTheme.SUCCESS, 16));
    private final KpiCard vatCard    = new KpiCard("VAT collected",    Icons.percent(AppTheme.TEXT_SECONDARY, 16));
    private final KpiCard ordersCard = new KpiCard("Completed orders", Icons.orders(AppTheme.TEXT_SECONDARY, 16));

    private final TopSellingItemsTableModel topItemsModel = new TopSellingItemsTableModel();
    private final CashierSalesTableModel cashierSalesModel = new CashierSalesTableModel();
    private final VoidReportTableModel voidReportModel = new VoidReportTableModel();

    private SalesReport currentSalesReport;
    private List<CashierSalesReport> currentCashierReport = new ArrayList<>();
    private List<Order> currentVoidReport = new ArrayList<>();
    private LocalDate lastFromDate;
    private LocalDate lastToDate;

    public ReportsPanel(AppContext context) {
        super(new BorderLayout(0, 16));
        this.context = context;

        setBackground(AppTheme.BACKGROUND);
        setBorder(BorderFactory.createEmptyBorder(20, 20, 20, 20));

        add(buildHeaderSection(), BorderLayout.NORTH);
        add(buildMainSection(), BorderLayout.CENTER);

        runReport(false);
        addComponentListener(new java.awt.event.ComponentAdapter() {
            @Override
            public void componentShown(java.awt.event.ComponentEvent e) {
                runReport(false);
            }
        });
    }

    private JPanel buildHeaderSection() {
        JPanel header = new JPanel(new MigLayout("insets 0, fillx, wrap 1", "[grow, fill]", "[]12[]"));
        header.setOpaque(false);

        JPanel titleRow = new JPanel(new MigLayout("insets 0, fillx", "[grow][]"));
        titleRow.setOpaque(false);

        JPanel titleBox = new JPanel(new MigLayout("insets 0, wrap 1, gapy 2"));
        titleBox.setOpaque(false);

        JLabel title = new JLabel("Sales reports");
        title.setFont(AppTheme.titleFont(AppTheme.FONT_SIZE_PAGE_TITLE));
        title.setForeground(AppTheme.TEXT_PRIMARY);

        JLabel subtitle = new JLabel("Review sales, popular items, and sales by cashier");
        subtitle.setFont(AppTheme.captionFont());
        subtitle.setForeground(AppTheme.TEXT_SECONDARY);

        titleBox.add(title);
        titleBox.add(subtitle);
        titleRow.add(titleBox, "growx");

        JPanel exportGroup = new JPanel(new MigLayout("insets 0", "[]8[]8[]"));
        exportGroup.setOpaque(false);

        JButton exportCsvBtn = createExportButton("Export CSV", Icons.fileText(AppTheme.TEXT_PRIMARY, 14));
        exportCsvBtn.addActionListener(e -> exportCsv());

        JButton exportExcelBtn = createExportButton("Export Excel", Icons.download(AppTheme.TEXT_PRIMARY, 14));
        exportExcelBtn.addActionListener(e -> exportExcel());

        JButton exportPdfBtn = createExportButton("Export PDF", Icons.download(AppTheme.TEXT_PRIMARY, 14));
        exportPdfBtn.addActionListener(e -> exportPdf());

        exportGroup.add(exportCsvBtn, "h 38!");
        exportGroup.add(exportExcelBtn, "h 38!");
        exportGroup.add(exportPdfBtn, "h 38!");
        titleRow.add(exportGroup, "align right");

        header.add(titleRow, "growx");

        JPanel filterBar = new SquirclePanel(new MigLayout("insets 12 16 12 16, fillx", "[]8[]16[]8[]16[]6[]6[]16[]push"));
        filterBar.setBackground(AppTheme.CARD);
        filterBar.setBorder(BorderFactory.createCompoundBorder(
                Squircle.border(AppTheme.BORDER, Squircle.PANEL_RADIUS),
                BorderFactory.createEmptyBorder(0, 0, 0, 0)));

        JLabel fromLabel = new JLabel("From");
        fromLabel.setFont(AppTheme.bodyFont());
        fromLabel.setForeground(AppTheme.TEXT_SECONDARY);

        JLabel toLabel = new JLabel("To");
        toLabel.setFont(AppTheme.bodyFont());
        toLabel.setForeground(AppTheme.TEXT_SECONDARY);

        JButton todayBtn = createPresetButton("Today");
        todayBtn.addActionListener(e -> {
            LocalDate today = LocalDate.now();
            fromPicker.setSelectedDate(today);
            toPicker.setSelectedDate(today);
            runReport();
        });

        JButton weekBtn = createPresetButton("This week");
        weekBtn.addActionListener(e -> {
            LocalDate today = LocalDate.now();
            fromPicker.setSelectedDate(today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)));
            toPicker.setSelectedDate(today);
            runReport();
        });

        JButton monthBtn = createPresetButton("This month");
        monthBtn.addActionListener(e -> {
            LocalDate today = LocalDate.now();
            fromPicker.setSelectedDate(today.with(TemporalAdjusters.firstDayOfMonth()));
            toPicker.setSelectedDate(today);
            runReport();
        });

        JButton runBtn = new JButton("Show results");
        runBtn.setFont(AppTheme.titleFont(AppTheme.FONT_SIZE_BODY));
        runBtn.setIcon(Icons.refresh(Color.WHITE, 14));
        runBtn.setIconTextGap(8);
        runBtn.setBackground(AppTheme.PRIMARY);
        runBtn.setForeground(Color.WHITE);
        runBtn.setFocusPainted(false);
        runBtn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        runBtn.setBorder(BorderFactory.createEmptyBorder(8, 18, 8, 18));
        runBtn.addActionListener(e -> runReport());

        filterBar.add(fromLabel);
        filterBar.add(fromPicker, "w 160!, h 36!");
        filterBar.add(toLabel);
        filterBar.add(toPicker, "w 160!, h 36!");
        filterBar.add(todayBtn, "h 36!");
        filterBar.add(weekBtn, "h 36!");
        filterBar.add(monthBtn, "h 36!");
        filterBar.add(runBtn, "h 36!");

        header.add(filterBar, "growx");

        return header;
    }

    private JPanel buildMainSection() {
        JPanel panel = new JPanel(new BorderLayout(0, 16));
        panel.setOpaque(false);

        JPanel kpiGrid = new JPanel(new MigLayout("insets 0, fillx", "[grow,fill]12[grow,fill]12[grow,fill]12[grow,fill]", "[]"));
        kpiGrid.setOpaque(false);
        kpiGrid.add(grossCard, "h 110!");
        kpiGrid.add(netCard, "h 110!");
        kpiGrid.add(vatCard, "h 110!");
        kpiGrid.add(ordersCard, "h 110!");
        panel.add(kpiGrid, BorderLayout.NORTH);

        panel.add(buildTabsPane(), BorderLayout.CENTER);
        return panel;
    }

    private JButton createPresetButton(String text) {
        JButton btn = new JButton(text);
        btn.setFont(AppTheme.bodyFont());
        btn.setBackground(AppTheme.CARD);
        btn.setForeground(AppTheme.TEXT_PRIMARY);
        btn.setBorder(BorderFactory.createEmptyBorder(6, 14, 6, 14));
        btn.setFocusPainted(false);
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        return btn;
    }

    private JButton createExportButton(String text, javax.swing.Icon icon) {
        JButton btn = new JButton(text);
        if (icon != null) {
            btn.setIcon(icon);
            btn.setIconTextGap(8);
        }
        btn.setFont(AppTheme.bodyFont());
        btn.setBackground(AppTheme.CARD);
        btn.setForeground(AppTheme.TEXT_PRIMARY);
        btn.setBorder(BorderFactory.createEmptyBorder(7, 16, 7, 16));
        btn.setFocusPainted(false);
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        return btn;
    }

    private JTabbedPane buildTabsPane() {
        JTabbedPane tabs = new JTabbedPane();
        tabs.setFont(AppTheme.titleFont(AppTheme.FONT_SIZE_BODY));

        tabs.addTab("Sales summary", Icons.reports(AppTheme.TEXT_SECONDARY, 15), buildSalesSummaryTab());
        tabs.addTab("Sales by cashier", Icons.users(AppTheme.TEXT_SECONDARY, 15), buildSalesByCashierTab());
        tabs.addTab("Voided orders", Icons.xCircle(AppTheme.TEXT_SECONDARY, 15), buildVoidReportTab());

        return tabs;
    }

    private JPanel buildSalesSummaryTab() {
        JPanel tableSection = new SquirclePanel(new BorderLayout(0, 10));
        tableSection.setBackground(AppTheme.CARD);
        tableSection.setBorder(BorderFactory.createCompoundBorder(
                Squircle.border(AppTheme.BORDER, Squircle.PANEL_RADIUS),
                BorderFactory.createEmptyBorder(16, 18, 16, 18)));

        JLabel tableTitle = new JLabel("Top selling items");
        tableTitle.setFont(AppTheme.titleFont(AppTheme.FONT_SIZE_SECTION_HEADER));
        tableTitle.setForeground(AppTheme.TEXT_PRIMARY);
        tableSection.add(tableTitle, BorderLayout.NORTH);

        JTable topTable = new JTable(topItemsModel);
        topTable.setRowHeight(ROW_HEIGHT);
        topTable.getTableHeader().setFont(AppTheme.titleFont(AppTheme.FONT_SIZE_TABLE_HEADER));
        topTable.setFont(AppTheme.bodyFont());
        StripedTableCellRenderer.apply(topTable);

        topTable.getColumnModel().getColumn(0).setPreferredWidth(300);
        topTable.getColumnModel().getColumn(1).setPreferredWidth(120);
        topTable.getColumnModel().getColumn(2).setPreferredWidth(160);

        JScrollPane scrollPane = new JScrollPane(topTable);
        scrollPane.setBorder(BorderFactory.createLineBorder(AppTheme.BORDER));
        tableSection.add(scrollPane, BorderLayout.CENTER);

        return tableSection;
    }

    private JPanel buildSalesByCashierTab() {
        JPanel panel = new SquirclePanel(new BorderLayout(0, 10));
        panel.setBackground(AppTheme.CARD);
        panel.setBorder(BorderFactory.createCompoundBorder(
                Squircle.border(AppTheme.BORDER, Squircle.PANEL_RADIUS),
                BorderFactory.createEmptyBorder(16, 18, 16, 18)));

        JTable cashierTable = new JTable(cashierSalesModel);
        cashierTable.setRowHeight(ROW_HEIGHT);
        cashierTable.getTableHeader().setFont(AppTheme.titleFont(AppTheme.FONT_SIZE_TABLE_HEADER));
        cashierTable.setFont(AppTheme.bodyFont());
        StripedTableCellRenderer.apply(cashierTable);

        cashierTable.getColumnModel().getColumn(0).setPreferredWidth(260);
        cashierTable.getColumnModel().getColumn(1).setPreferredWidth(120);
        cashierTable.getColumnModel().getColumn(2).setPreferredWidth(160);

        JScrollPane scrollPane = new JScrollPane(cashierTable);
        scrollPane.setBorder(BorderFactory.createLineBorder(AppTheme.BORDER));
        panel.add(scrollPane, BorderLayout.CENTER);
        return panel;
    }

    private JPanel buildVoidReportTab() {
        JPanel panel = new SquirclePanel(new BorderLayout(0, 10));
        panel.setBackground(AppTheme.CARD);
        panel.setBorder(BorderFactory.createCompoundBorder(
                Squircle.border(AppTheme.BORDER, Squircle.PANEL_RADIUS),
                BorderFactory.createEmptyBorder(16, 18, 16, 18)));

        JTable voidTable = new JTable(voidReportModel);
        voidTable.setRowHeight(ROW_HEIGHT);
        voidTable.getTableHeader().setFont(AppTheme.titleFont(AppTheme.FONT_SIZE_TABLE_HEADER));
        voidTable.setFont(AppTheme.bodyFont());
        StripedTableCellRenderer.apply(voidTable);

        voidTable.getColumnModel().getColumn(0).setPreferredWidth(90);
        voidTable.getColumnModel().getColumn(1).setPreferredWidth(160);
        voidTable.getColumnModel().getColumn(2).setPreferredWidth(140);
        voidTable.getColumnModel().getColumn(3).setPreferredWidth(120);
        voidTable.getColumnModel().getColumn(4).setPreferredWidth(220);

        JScrollPane scrollPane = new JScrollPane(voidTable);
        scrollPane.setBorder(BorderFactory.createLineBorder(AppTheme.BORDER));
        panel.add(scrollPane, BorderLayout.CENTER);
        return panel;
    }

    public void refresh() {
        runReport(false);
    }

    private void runReport() {
        runReport(true);
    }

    private void runReport(boolean showModalErrors) {
        LocalDate fromDate = fromPicker.getSelectedDate();
        LocalDate toDate   = toPicker.getSelectedDate();

        if (fromDate.isAfter(toDate)) {
            if (showModalErrors) {
                JOptionPane.showMessageDialog(this, "The start date must be on or before the end date.",
                        "Invalid date range", JOptionPane.WARNING_MESSAGE);
            }
            return;
        }

        Instant from = fromDate.atStartOfDay(ZoneId.systemDefault()).toInstant();
        Instant to   = toDate.plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant();

        currentSalesReport  = context.reportService().salesReport(from, to);
        currentCashierReport = context.reportService().salesByCashier(from, to);
        currentVoidReport    = context.reportService().voidReport(from, to);
        lastFromDate = fromDate;
        lastToDate   = toDate;

        grossCard.setValue(MoneyFormatter.format(currentSalesReport.grossRevenue()));
        netCard.setValue(MoneyFormatter.format(currentSalesReport.netRevenue()));
        vatCard.setValue(MoneyFormatter.format(currentSalesReport.vatCollected()));
        ordersCard.setValue(String.valueOf(currentSalesReport.orderCount()));

        topItemsModel.setItems(currentSalesReport.topSellingItems());
        cashierSalesModel.setItems(currentCashierReport);
        voidReportModel.setOrders(currentVoidReport);
    }

    private boolean ensureReportReadyForExport() {
        LocalDate fromDate = fromPicker.getSelectedDate();
        LocalDate toDate = toPicker.getSelectedDate();
        if (currentSalesReport == null
                || !Objects.equals(fromDate, lastFromDate)
                || !Objects.equals(toDate, lastToDate)) {
            runReport(true);
        }
        return currentSalesReport != null
                && Objects.equals(fromPicker.getSelectedDate(), lastFromDate)
                && Objects.equals(toPicker.getSelectedDate(), lastToDate);
    }

    private boolean confirmOverwriteIfExists(File file) {
        if (!file.exists()) {
            return true;
        }
        int choice = JOptionPane.showConfirmDialog(this,
                "File '" + file.getName() + "' already exists. Replace it?",
                "Confirm overwrite",
                JOptionPane.YES_NO_OPTION,
                JOptionPane.WARNING_MESSAGE);
        return choice == JOptionPane.YES_OPTION;
    }

    private void exportCsv() {
        if (!ensureReportReadyForExport()) {
            return;
        }
        LocalDate exportFrom = lastFromDate != null ? lastFromDate : fromPicker.getSelectedDate();
        LocalDate exportTo   = lastToDate != null ? lastToDate : toPicker.getSelectedDate();

        JFileChooser chooser = new JFileChooser();
        chooser.setSelectedFile(new File("sales_report_" + LocalDate.now() + ".csv"));
        if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) {
            return;
        }
        File file = chooser.getSelectedFile();
        if (!file.getName().toLowerCase().endsWith(".csv")) {
            file = new File(file.getAbsolutePath() + ".csv");
        }
        if (!confirmOverwriteIfExists(file)) {
            return;
        }

        boolean exported = false;
        try (Writer out = new OutputStreamWriter(new FileOutputStream(file), StandardCharsets.UTF_8);
             CSVPrinter printer = new CSVPrinter(out, CSVFormat.DEFAULT)) {

            out.write('\uFEFF');
            printer.printRecord(CsvSanitizer.sanitizeArray("SALES SUMMARY REPORT", "From: " + exportFrom, "To: " + exportTo));
            printer.printRecord(CsvSanitizer.sanitizeArray("Gross Revenue", MoneyFormatter.format(currentSalesReport.grossRevenue())));
            printer.printRecord(CsvSanitizer.sanitizeArray("Net Revenue", MoneyFormatter.format(currentSalesReport.netRevenue())));
            printer.printRecord(CsvSanitizer.sanitizeArray("VAT Collected", MoneyFormatter.format(currentSalesReport.vatCollected())));
            printer.printRecord(CsvSanitizer.sanitizeArray("Total Orders", currentSalesReport.orderCount()));
            printer.println();

            printer.printRecord(CsvSanitizer.sanitizeArray("TOP SELLING ITEMS"));
            printer.printRecord(CsvSanitizer.sanitizeArray("Item Name", "Quantity Sold", "Total Revenue"));
            for (TopSellingItem item : currentSalesReport.topSellingItems()) {
                printer.printRecord(CsvSanitizer.sanitizeArray(item.itemName(), item.quantitySold(), MoneyFormatter.format(item.revenue())));
            }
            printer.println();

            printer.printRecord(CsvSanitizer.sanitizeArray("SALES BY CASHIER"));
            printer.printRecord(CsvSanitizer.sanitizeArray("Cashier", "Total Orders", "Total Revenue"));
            if (currentCashierReport != null) {
                for (CashierSalesReport c : currentCashierReport) {
                    printer.printRecord(CsvSanitizer.sanitizeArray(c.cashierName(), c.orderCount(), MoneyFormatter.format(c.totalSales())));
                }
            }
            printer.println();

            printer.printRecord(CsvSanitizer.sanitizeArray("VOIDED ORDERS"));
            printer.printRecord(CsvSanitizer.sanitizeArray("Order #", "Date Voided", "Cashier", "Order Total", "Reason"));
            if (currentVoidReport != null) {
                for (Order o : currentVoidReport) {
                    printer.printRecord(CsvSanitizer.sanitizeArray(
                            o.orderNumber(),
                            o.voidedAt() != null ? DATETIME_FORMAT.format(o.voidedAt()) : "-",
                            o.cashierName(),
                            MoneyFormatter.format(o.totalDue()),
                            o.voidReason() != null ? o.voidReason() : ""));
                }
            }
            exported = true;
        } catch (IOException ex) {
            JOptionPane.showMessageDialog(this,
                    "Could not export CSV: " + InputFilters.safeErrorMessage(ex, "Unexpected error."),
                    "Export failed", JOptionPane.ERROR_MESSAGE);
        }
        if (exported) {
            JOptionPane.showMessageDialog(this, "CSV saved to " + file.getName(), "Export complete", JOptionPane.INFORMATION_MESSAGE);
        }
    }

    private void exportExcel() {
        if (!ensureReportReadyForExport()) {
            return;
        }
        LocalDate exportFrom = lastFromDate != null ? lastFromDate : fromPicker.getSelectedDate();
        LocalDate exportTo   = lastToDate != null ? lastToDate : toPicker.getSelectedDate();

        JFileChooser chooser = new JFileChooser();
        chooser.setSelectedFile(new File("sales_report_" + LocalDate.now() + ".xlsx"));
        chooser.setFileFilter(new FileNameExtensionFilter("Excel Spreadsheet (*.xlsx)", "xlsx"));
        if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) {
            return;
        }
        File file = chooser.getSelectedFile();
        if (!file.getName().toLowerCase().endsWith(".xlsx")) {
            file = new File(file.getAbsolutePath() + ".xlsx");
        }
        if (!confirmOverwriteIfExists(file)) {
            return;
        }

        boolean exported = false;
        try (XSSFWorkbook workbook = new XSSFWorkbook();
             FileOutputStream out = new FileOutputStream(file)) {

            CellStyle currencyStyle = workbook.createCellStyle();
            DataFormat dataFormat = workbook.createDataFormat();
            currencyStyle.setDataFormat(dataFormat.getFormat("#,##0.00"));

            Sheet sheet1 = workbook.createSheet("Sales & Top Items");
            Row periodRow = sheet1.createRow(0);
            periodRow.createCell(0).setCellValue(CsvSanitizer.sanitize("Report Period"));
            periodRow.createCell(1).setCellValue(CsvSanitizer.sanitize(exportFrom + " to " + exportTo));

            Row r0 = sheet1.createRow(1);
            r0.createCell(0).setCellValue(CsvSanitizer.sanitize("Gross Revenue"));
            setCurrencyCell(r0.createCell(1), currentSalesReport.grossRevenue().toBigDecimal().doubleValue(), currencyStyle);

            Row r1 = sheet1.createRow(2);
            r1.createCell(0).setCellValue(CsvSanitizer.sanitize("Net Revenue"));
            setCurrencyCell(r1.createCell(1), currentSalesReport.netRevenue().toBigDecimal().doubleValue(), currencyStyle);

            Row r2 = sheet1.createRow(3);
            r2.createCell(0).setCellValue(CsvSanitizer.sanitize("VAT Collected"));
            setCurrencyCell(r2.createCell(1), currentSalesReport.vatCollected().toBigDecimal().doubleValue(), currencyStyle);

            Row r3 = sheet1.createRow(4);
            r3.createCell(0).setCellValue(CsvSanitizer.sanitize("Total Orders"));
            r3.createCell(1).setCellValue((double) currentSalesReport.orderCount());

            Row header1 = sheet1.createRow(6);
            header1.createCell(0).setCellValue(CsvSanitizer.sanitize("Item Name"));
            header1.createCell(1).setCellValue(CsvSanitizer.sanitize("Quantity Sold"));
            header1.createCell(2).setCellValue(CsvSanitizer.sanitize("Total Revenue"));

            int rowIdx = 7;
            for (TopSellingItem item : currentSalesReport.topSellingItems()) {
                Row row = sheet1.createRow(rowIdx++);
                row.createCell(0).setCellValue(CsvSanitizer.sanitize(item.itemName()));
                row.createCell(1).setCellValue((double) item.quantitySold());
                setCurrencyCell(row.createCell(2), item.revenue().toBigDecimal().doubleValue(), currencyStyle);
            }

            Sheet sheet2 = workbook.createSheet("Sales by cashier");
            Row header2 = sheet2.createRow(0);
            header2.createCell(0).setCellValue(CsvSanitizer.sanitize("Cashier"));
            header2.createCell(1).setCellValue(CsvSanitizer.sanitize("Total Orders"));
            header2.createCell(2).setCellValue(CsvSanitizer.sanitize("Total Revenue"));
            int rowIdx2 = 1;
            if (currentCashierReport != null) {
                for (CashierSalesReport c : currentCashierReport) {
                    Row row = sheet2.createRow(rowIdx2++);
                    row.createCell(0).setCellValue(CsvSanitizer.sanitize(c.cashierName()));
                    row.createCell(1).setCellValue((double) c.orderCount());
                    setCurrencyCell(row.createCell(2), c.totalSales().toBigDecimal().doubleValue(), currencyStyle);
                }
            }

            Sheet sheet3 = workbook.createSheet("Voided orders");
            Row header3 = sheet3.createRow(0);
            header3.createCell(0).setCellValue(CsvSanitizer.sanitize("Order #"));
            header3.createCell(1).setCellValue(CsvSanitizer.sanitize("Date Voided"));
            header3.createCell(2).setCellValue(CsvSanitizer.sanitize("Cashier"));
            header3.createCell(3).setCellValue(CsvSanitizer.sanitize("Order Total"));
            header3.createCell(4).setCellValue(CsvSanitizer.sanitize("Reason"));
            int rowIdx3 = 1;
            if (currentVoidReport != null) {
                for (Order o : currentVoidReport) {
                    Row row = sheet3.createRow(rowIdx3++);
                    row.createCell(0).setCellValue(CsvSanitizer.sanitize(o.orderNumber()));
                    row.createCell(1).setCellValue(CsvSanitizer.sanitize(
                            o.voidedAt() != null ? DATETIME_FORMAT.format(o.voidedAt()) : "-"));
                    row.createCell(2).setCellValue(CsvSanitizer.sanitize(o.cashierName()));
                    setCurrencyCell(row.createCell(3), o.totalDue().toBigDecimal().doubleValue(), currencyStyle);
                    row.createCell(4).setCellValue(CsvSanitizer.sanitize(o.voidReason() != null ? o.voidReason() : ""));
                }
            }

            workbook.write(out);
            exported = true;
        } catch (IOException ex) {
            JOptionPane.showMessageDialog(this,
                    "Could not export Excel file: " + InputFilters.safeErrorMessage(ex, "Unexpected error."),
                    "Export failed", JOptionPane.ERROR_MESSAGE);
        }
        if (exported) {
            JOptionPane.showMessageDialog(this, "Excel file saved to " + file.getName(), "Export complete", JOptionPane.INFORMATION_MESSAGE);
        }
    }

    private static void setCurrencyCell(Cell cell, double amount, CellStyle currencyStyle) {
        cell.setCellValue(amount);
        cell.setCellStyle(currencyStyle);
    }

    private void exportPdf() {
        if (!ensureReportReadyForExport()) {
            return;
        }
        LocalDate exportFrom = lastFromDate != null ? lastFromDate : fromPicker.getSelectedDate();
        LocalDate exportTo   = lastToDate != null ? lastToDate : toPicker.getSelectedDate();

        JFileChooser chooser = new JFileChooser();
        chooser.setSelectedFile(new File("sales_report_" + LocalDate.now() + ".pdf"));
        chooser.setFileFilter(new FileNameExtensionFilter("PDF Document (*.pdf)", "pdf"));
        if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) {
            return;
        }
        File file = chooser.getSelectedFile();
        if (!file.getName().toLowerCase().endsWith(".pdf")) {
            file = new File(file.getAbsolutePath() + ".pdf");
        }
        if (!confirmOverwriteIfExists(file)) {
            return;
        }

        boolean exported = false;
        PDType1Font fontBold = new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD);
        PDType1Font fontRegular = new PDType1Font(Standard14Fonts.FontName.HELVETICA);

        try (PDDocument document = new PDDocument()) {
            try (PdfLineWriter writer = new PdfLineWriter(document)) {
                writer.writeLine(fontBold, 16, 22f,
                        "Sales Summary Report (" + exportFrom + " to " + exportTo + ")");
                writer.writeLine(fontRegular, 11, 16f,
                        "Gross Revenue: " + MoneyFormatter.format(currentSalesReport.grossRevenue()));
                writer.writeLine(fontRegular, 11, 16f,
                        "Net Revenue: " + MoneyFormatter.format(currentSalesReport.netRevenue()));
                writer.writeLine(fontRegular, 11, 16f,
                        "VAT Collected: " + MoneyFormatter.format(currentSalesReport.vatCollected()));
                writer.writeLine(fontRegular, 11, 16f,
                        "Total Orders: " + currentSalesReport.orderCount());
                writer.blankLine(12f);

                writer.writeLine(fontBold, 12, 16f, "Top selling items:");
                if (currentSalesReport.topSellingItems().isEmpty()) {
                    writer.writeLine(fontRegular, 10, 14f, "No items sold in this period.");
                } else {
                    for (TopSellingItem item : currentSalesReport.topSellingItems()) {
                        String line = String.format("- %s | Qty: %d | Total: %s",
                                item.itemName(), item.quantitySold(), MoneyFormatter.format(item.revenue()));
                        writer.writeWrapped(fontRegular, 10, 14f, line);
                    }
                }
                writer.blankLine(12f);

                writer.writeLine(fontBold, 12, 16f, "Sales by cashier:");
                if (currentCashierReport == null || currentCashierReport.isEmpty()) {
                    writer.writeLine(fontRegular, 10, 14f, "No cashier sales in this period.");
                } else {
                    for (CashierSalesReport c : currentCashierReport) {
                        String line = String.format("- %s | Orders: %d | Total: %s",
                                c.cashierName(), c.orderCount(), MoneyFormatter.format(c.totalSales()));
                        writer.writeWrapped(fontRegular, 10, 14f, line);
                    }
                }
                writer.blankLine(12f);

                writer.writeLine(fontBold, 12, 16f, "Voided orders:");
                if (currentVoidReport == null || currentVoidReport.isEmpty()) {
                    writer.writeLine(fontRegular, 10, 14f, "No voided orders in this period.");
                } else {
                    for (Order o : currentVoidReport) {
                        String voidedAt = o.voidedAt() != null ? DATETIME_FORMAT.format(o.voidedAt()) : "-";
                        String reason = o.voidReason() != null ? o.voidReason() : "";
                        String line = String.format("- #%s | %s | %s | %s | Reason: %s",
                                o.orderNumber(), voidedAt, o.cashierName(), MoneyFormatter.format(o.totalDue()), reason);
                        writer.writeWrapped(fontRegular, 10, 14f, line);
                    }
                }
            }

            document.save(file);
            exported = true;
        } catch (IOException | IllegalArgumentException ex) {
            JOptionPane.showMessageDialog(this,
                    "Could not export PDF: " + InputFilters.safeErrorMessage(ex, "Unexpected error."),
                    "Export failed", JOptionPane.ERROR_MESSAGE);
        }
        if (exported) {
            JOptionPane.showMessageDialog(this, "PDF saved to " + file.getName(), "Export complete", JOptionPane.INFORMATION_MESSAGE);
        }
    }

    private static final class PdfLineWriter implements AutoCloseable {
        private static final float MARGIN = 50f;
        private static final float START_Y = PDRectangle.LETTER.getHeight() - MARGIN;
        private static final int MAX_LINE_CHARS = 92;

        private final PDDocument document;
        private PDPageContentStream stream;
        private float y;

        PdfLineWriter(PDDocument document) throws IOException {
            this.document = document;
            openNewPage();
        }

        private void openNewPage() throws IOException {
            closeCurrentStream();
            PDPage page = new PDPage(PDRectangle.LETTER);
            document.addPage(page);
            stream = new PDPageContentStream(document, page);
            y = START_Y;
        }

        private void closeCurrentStream() throws IOException {
            if (stream != null) {
                stream.close();
                stream = null;
            }
        }

        void blankLine(float height) throws IOException {
            if (y - height < MARGIN) {
                openNewPage();
            } else {
                y -= height;
            }
        }

        void writeWrapped(PDFont font, float fontSize, float leading, String text) throws IOException {
            String safe = PdfTextSanitizer.sanitize(text);
            if (safe.length() <= MAX_LINE_CHARS) {
                writeSanitizedLine(font, fontSize, leading, safe);
                return;
            }
            int idx = 0;
            while (idx < safe.length()) {
                int end = Math.min(idx + MAX_LINE_CHARS, safe.length());
                if (end < safe.length()) {
                    int space = safe.lastIndexOf(' ', end);
                    if (space > idx) {
                        end = space;
                    }
                }
                writeSanitizedLine(font, fontSize, leading, safe.substring(idx, end).trim());
                idx = end;
                while (idx < safe.length() && safe.charAt(idx) == ' ') {
                    idx++;
                }
            }
        }

        void writeLine(PDFont font, float fontSize, float leading, String text) throws IOException {
            writeSanitizedLine(font, fontSize, leading, PdfTextSanitizer.sanitize(text));
        }

        private void writeSanitizedLine(PDFont font, float fontSize, float leading, String safeText) throws IOException {
            if (y < MARGIN) {
                openNewPage();
            }
            stream.beginText();
            stream.setFont(font, fontSize);
            stream.newLineAtOffset(MARGIN, y);
            stream.showText(safeText);
            stream.endText();
            y -= leading;
        }

        @Override
        public void close() throws IOException {
            closeCurrentStream();
        }
    }

    private static final class TopSellingItemsTableModel extends AbstractTableModel {
        private static final String[] COLUMNS = {"Item", "Sold", "Sales"};
        private List<TopSellingItem> items = new ArrayList<>();

        void setItems(List<TopSellingItem> items) { this.items = new ArrayList<>(items); fireTableDataChanged(); }

        @Override public int getRowCount()    { return items.size(); }
        @Override public int getColumnCount() { return COLUMNS.length; }
        @Override public String getColumnName(int col) { return COLUMNS[col]; }

        @Override
        public Object getValueAt(int row, int col) {
            TopSellingItem item = items.get(row);
            return switch (col) {
                case 0 -> item.itemName();
                case 1 -> item.quantitySold();
                case 2 -> MoneyFormatter.format(item.revenue());
                default -> "";
            };
        }
    }

    private static final class CashierSalesTableModel extends AbstractTableModel {
        private static final String[] COLUMNS = {"Cashier", "Orders", "Sales"};
        private List<CashierSalesReport> items = new ArrayList<>();

        void setItems(List<CashierSalesReport> items) { this.items = new ArrayList<>(items); fireTableDataChanged(); }

        @Override public int getRowCount()    { return items.size(); }
        @Override public int getColumnCount() { return COLUMNS.length; }
        @Override public String getColumnName(int col) { return COLUMNS[col]; }

        @Override
        public Object getValueAt(int row, int col) {
            CashierSalesReport c = items.get(row);
            return switch (col) {
                case 0 -> c.cashierName();
                case 1 -> c.orderCount();
                case 2 -> MoneyFormatter.format(c.totalSales());
                default -> "";
            };
        }
    }

    private static final class VoidReportTableModel extends AbstractTableModel {
        private static final String[] COLUMNS = {"Order #", "Date voided", "Cashier", "Order total", "Reason"};
        private List<Order> orders = new ArrayList<>();

        void setOrders(List<Order> orders) { this.orders = new ArrayList<>(orders); fireTableDataChanged(); }

        @Override public int getRowCount()    { return orders.size(); }
        @Override public int getColumnCount() { return COLUMNS.length; }
        @Override public String getColumnName(int col) { return COLUMNS[col]; }

        @Override
        public Object getValueAt(int row, int col) {
            Order o = orders.get(row);
            return switch (col) {
                case 0 -> o.orderNumber();
                case 1 -> o.voidedAt() != null ? DATETIME_FORMAT.format(o.voidedAt()) : "-";
                case 2 -> o.cashierName();
                case 3 -> MoneyFormatter.format(o.totalDue());
                case 4 -> o.voidReason() != null ? o.voidReason() : "";
                default -> "";
            };
        }
    }
}
