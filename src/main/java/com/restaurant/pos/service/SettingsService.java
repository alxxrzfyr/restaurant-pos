package com.restaurant.pos.service;

import com.restaurant.pos.exception.ValidationException;
import com.restaurant.pos.model.AuditEventType;
import com.restaurant.pos.model.BusinessSettings;
import com.restaurant.pos.repository.SettingsRepository;
import com.restaurant.pos.validation.Validator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

public final class SettingsService {

    private static final Logger log = LoggerFactory.getLogger(SettingsService.class);

    private static final String KEY_BUSINESS_NAME = "business.name";
    private static final String KEY_BRANCH_NAME = "business.branchName";
    private static final String KEY_ADDRESS = "business.address";
    private static final String KEY_PHONE = "business.phone";
    private static final String KEY_TIN = "business.tin";
    private static final String KEY_VAT_REG_NO = "business.vatRegNo";
    private static final String KEY_BIR_PERMIT_NO = "business.birPermitNo";
    private static final String KEY_POS_SERIAL_NO = "business.posSerialNo";
    private static final String KEY_MACHINE_NO = "business.machineNo";
    private static final String KEY_VAT_RATE = "business.vatRatePercent";
    private static final String KEY_PRINTER_TYPE = "printer.type";
    private static final String KEY_PRINTER_NAME = "printer.name";

    private static final String DEFAULT_PRINTER_TYPE = "Standard printer";
    private static final BigDecimal DEFAULT_VAT_RATE = new BigDecimal("12.00");
    private static final Set<String> ALLOWED_PRINTER_TYPES = Set.of(
            "NONE",
            "STANDARD",
            "THERMAL",
            "Standard printer",
            "Thermal receipt printer",
            "Thermal 80mm"
    );

    private final SettingsRepository settingsRepository;
    private final AuthService authService;
    private final AuditService auditService;

    public SettingsService(SettingsRepository settingsRepository, AuthService authService, AuditService auditService) {
        this.settingsRepository = settingsRepository;
        this.authService = authService;
        this.auditService = auditService;
    }

    public BusinessSettings load() {
        Map<String, String> all = settingsRepository.getAll();
        String vatRaw = all.get(KEY_VAT_RATE);
        String printerType = all.get(KEY_PRINTER_TYPE);
        return BusinessSettings.builder()
                .businessName(all.getOrDefault(KEY_BUSINESS_NAME, ""))
                .branchName(all.getOrDefault(KEY_BRANCH_NAME, ""))
                .address(all.getOrDefault(KEY_ADDRESS, ""))
                .phone(all.getOrDefault(KEY_PHONE, ""))
                .tin(all.getOrDefault(KEY_TIN, ""))
                .vatRegNo(all.getOrDefault(KEY_VAT_REG_NO, ""))
                .birPermitNo(all.getOrDefault(KEY_BIR_PERMIT_NO, ""))
                .posSerialNo(all.getOrDefault(KEY_POS_SERIAL_NO, ""))
                .machineNo(all.getOrDefault(KEY_MACHINE_NO, ""))
                .vatRatePercent(parseVatOrDefault(vatRaw))
                .printerType(printerType == null || printerType.isBlank() ? DEFAULT_PRINTER_TYPE : printerType)
                .printerName(all.getOrDefault(KEY_PRINTER_NAME, ""))
                .build();
    }

    public BigDecimal currentVatRatePercent() {
        return parseVatOrDefault(settingsRepository.get(KEY_VAT_RATE).orElse(null));
    }

    public void save(BusinessSettings settings, long actingUserId, String actingUsername) {
        authService.requireAdmin(actingUserId);
        if (settings == null) {
            throw new IllegalArgumentException("Settings must not be null.");
        }

        String businessName;
        String branchName;
        String address;
        String phone;
        String tin;
        String vatRegNo;
        String birPermitNo;
        String posSerialNo;
        String machineNo;
        BigDecimal vatRate;
        String printerType;
        String printerName;

        try {
            businessName = Validator.requireValidName(settings.businessName(), "Restaurant name");
            vatRate = Validator.requireValidVatRate(settings.vatRatePercent());
            branchName = Validator.requireOptionalText(settings.branchName(), "Branch name", 100);
            address = Validator.requireOptionalText(settings.address(), "Address", 200);
            phone = Validator.requireOptionalPhone(settings.phone());
            tin = Validator.requireOptionalText(settings.tin(), "TIN", 50);
            vatRegNo = Validator.requireOptionalText(settings.vatRegNo(), "VAT registration no.", 50);
            birPermitNo = Validator.requireOptionalText(settings.birPermitNo(), "BIR permit no.", 50);
            posSerialNo = Validator.requireOptionalText(settings.posSerialNo(), "POS serial no.", 50);
            machineNo = Validator.requireOptionalText(settings.machineNo(), "Machine no.", 50);
            printerName = Validator.requireOptionalText(settings.printerName(), "Printer name", 120);
            printerType = validatePrinterType(settings.printerType());
        } catch (ValidationException ex) {
            throw new IllegalArgumentException(ex.getMessage(), ex);
        }

        Map<String, String> entries = new LinkedHashMap<>();
        entries.put(KEY_BUSINESS_NAME, businessName);
        entries.put(KEY_BRANCH_NAME, branchName);
        entries.put(KEY_ADDRESS, address);
        entries.put(KEY_PHONE, phone);
        entries.put(KEY_TIN, tin);
        entries.put(KEY_VAT_REG_NO, vatRegNo);
        entries.put(KEY_BIR_PERMIT_NO, birPermitNo);
        entries.put(KEY_POS_SERIAL_NO, posSerialNo);
        entries.put(KEY_MACHINE_NO, machineNo);
        entries.put(KEY_VAT_RATE, vatRate.toPlainString());
        entries.put(KEY_PRINTER_TYPE, printerType);
        entries.put(KEY_PRINTER_NAME, printerName);
        settingsRepository.setAll(entries);

        auditService.record(AuditEventType.SETTINGS_CHANGED, actingUserId, actingUsername, "business settings updated");
    }

    private static String validatePrinterType(String rawPrinterType) {
        if (rawPrinterType == null || rawPrinterType.isBlank()) {
            return DEFAULT_PRINTER_TYPE;
        }
        String trimmed = Validator.requireOptionalText(rawPrinterType, "Printer type", 50);
        if (!ALLOWED_PRINTER_TYPES.contains(trimmed)) {
            throw new ValidationException("Unsupported printer type: " + trimmed);
        }
        return trimmed;
    }

    private static BigDecimal parseVatOrDefault(String vatRaw) {
        if (vatRaw == null || vatRaw.isBlank()) {
            return DEFAULT_VAT_RATE;
        }
        try {
            return Validator.parseVatRate(vatRaw);
        } catch (IllegalArgumentException | ValidationException ex) {
            log.warn("Invalid stored VAT rate '{}', falling back to {}", vatRaw, DEFAULT_VAT_RATE, ex);
            return DEFAULT_VAT_RATE;
        }
    }
}
