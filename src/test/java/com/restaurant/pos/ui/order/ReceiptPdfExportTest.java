package com.restaurant.pos.ui.order;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertTrue;

class ReceiptPdfExportTest {

    @TempDir
    Path tempDir;

    @Test
    void writeReceiptPdfSanitizesSpecialCharactersAndPaginatesLongReceipts() throws IOException {
        StringBuilder receipt = new StringBuilder();
        receipt.append("------------------------------------------\r\n");
        receipt.append("Order #0042\r\n");
        receipt.append("Caf\u00E9 \u201CSpecial\u201D \u2014 Dine In \uD83C\uDF5C \u9EBA\r\n");
        receipt.append("Price: \u20B1120.00\r\n");
        for (int i = 1; i <= 90; i++) {
            receipt.append(String.format("%02d  Menu Item Line %02d             10.00\r\n", i, i));
        }
        receipt.append("==========================================\r\n");
        receipt.append("TOTAL                          \u20B1900.00\r\n");

        File pdfFile = tempDir.resolve("multi-page-receipt.pdf").toFile();
        ReceiptDialog.writeReceiptPdf(receipt.toString(), pdfFile);

        assertTrue(Files.isRegularFile(pdfFile.toPath()));
        assertTrue(Files.size(pdfFile.toPath()) > 0);

        try (PDDocument doc = Loader.loadPDF(pdfFile)) {
            assertTrue(doc.getNumberOfPages() >= 2,
                    "Expected >= 2 pages for 95-line receipt, got " + doc.getNumberOfPages());

            String extracted = new PDFTextStripper().getText(doc);
            assertTrue(extracted.contains("Order #0042"));
            assertTrue(extracted.contains("Caf\u00E9 \"Special\" - Dine In ? ?"));
            assertTrue(extracted.contains("PHP 120.00"));
            assertTrue(extracted.contains("Menu Item Line 90"));
            assertTrue(extracted.contains("TOTAL"));
            assertTrue(extracted.contains("PHP 900.00"));
        }
    }
}
