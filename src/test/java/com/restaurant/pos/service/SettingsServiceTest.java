package com.restaurant.pos.service;

import com.restaurant.pos.config.AppConfig;
import com.restaurant.pos.database.ConnectionManager;
import com.restaurant.pos.database.DataSourceProvider;
import com.restaurant.pos.database.MigrationRunner;
import com.restaurant.pos.exception.UnauthorizedException;
import com.restaurant.pos.model.AuditEventType;
import com.restaurant.pos.model.BusinessSettings;
import com.restaurant.pos.model.Role;
import com.restaurant.pos.model.User;
import com.restaurant.pos.repository.sqlite.SqliteAuditEventRepository;
import com.restaurant.pos.repository.sqlite.SqliteSettingsRepository;
import com.restaurant.pos.repository.sqlite.SqliteUserRepository;
import com.zaxxer.hikari.HikariDataSource;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SettingsServiceTest {

    @TempDir
    Path tempDir;

    @Test
    void savesAndReloadsAllBusinessSettingsIncludingPrinterFields() {
        try (HikariDataSource ds = DataSourceProvider.create(new AppConfig(), tempDir)) {
            MigrationRunner.migrate(ds);
            ConnectionManager cm = new ConnectionManager(ds);
            SqliteUserRepository userRepo = new SqliteUserRepository(cm);
            SqliteSettingsRepository settingsRepo = new SqliteSettingsRepository(cm);
            SqliteAuditEventRepository auditRepo = new SqliteAuditEventRepository(cm);
            AuditService auditService = new AuditService(auditRepo);
            AuthService authService = new AuthService(userRepo, auditService, new AppConfig(), null);
            SettingsService settingsService = new SettingsService(settingsRepo, authService, auditService);

            User admin = userRepo.insert(User.builder()
                    .username("admin")
                    .displayName("Admin")
                    .passwordHash("hash")
                    .role(Role.ADMINISTRATOR)
                    .build());

            BusinessSettings expected = BusinessSettings.builder()
                    .businessName("Manila Grill House")
                    .branchName("BGC Flagship")
                    .address("5th Ave, Bonifacio Global City")
                    .phone("0917-555-0101")
                    .tin("123-456-789-000")
                    .vatRegNo("VAT-009988")
                    .birPermitNo("BIR-2026-777")
                    .posSerialNo("POS-SN-101")
                    .machineNo("MIN-998877")
                    .vatRatePercent(new BigDecimal("10.50"))
                    .printerType("Thermal 80mm")
                    .printerName("EPSON TM-T82")
                    .build();

            settingsService.save(expected, admin.id(), admin.username());

            BusinessSettings reloaded = settingsService.load();
            assertEquals("Manila Grill House", reloaded.businessName());
            assertEquals("BGC Flagship", reloaded.branchName());
            assertEquals("5th Ave, Bonifacio Global City", reloaded.address());
            assertEquals("0917-555-0101", reloaded.phone());
            assertEquals("123-456-789-000", reloaded.tin());
            assertEquals("VAT-009988", reloaded.vatRegNo());
            assertEquals("BIR-2026-777", reloaded.birPermitNo());
            assertEquals("POS-SN-101", reloaded.posSerialNo());
            assertEquals("MIN-998877", reloaded.machineNo());
            assertEquals(0, new BigDecimal("10.50").compareTo(reloaded.vatRatePercent()));
            assertEquals("Thermal 80mm", reloaded.printerType());
            assertEquals("EPSON TM-T82", reloaded.printerName());
            assertEquals(0, new BigDecimal("10.50").compareTo(settingsService.currentVatRatePercent()));

            Map<String, String> raw = settingsRepo.getAll();
            assertEquals("Thermal 80mm", raw.get("printer.type"));
            assertEquals("EPSON TM-T82", raw.get("printer.name"));
            assertTrue(auditRepo.findByDateRange(Instant.EPOCH, Instant.now().plusSeconds(60)).stream()
                    .anyMatch(e -> e.eventType() == AuditEventType.SETTINGS_CHANGED));
        }
    }

    @Test
    void saveRejectsBlankBusinessNameInvalidVatAndNonAdminCaller() {
        try (HikariDataSource ds = DataSourceProvider.create(new AppConfig(), tempDir)) {
            MigrationRunner.migrate(ds);
            ConnectionManager cm = new ConnectionManager(ds);
            SqliteUserRepository userRepo = new SqliteUserRepository(cm);
            SqliteSettingsRepository settingsRepo = new SqliteSettingsRepository(cm);
            SqliteAuditEventRepository auditRepo = new SqliteAuditEventRepository(cm);
            AuditService auditService = new AuditService(auditRepo);
            AuthService authService = new AuthService(userRepo, auditService, new AppConfig(), null);
            SettingsService settingsService = new SettingsService(settingsRepo, authService, auditService);

            User admin = userRepo.insert(User.builder()
                    .username("admin")
                    .displayName("Admin")
                    .passwordHash("hash")
                    .role(Role.ADMINISTRATOR)
                    .build());
            User cashier = userRepo.insert(User.builder()
                    .username("cashier1")
                    .displayName("Cashier One")
                    .passwordHash("hash")
                    .role(Role.CASHIER)
                    .build());

            BusinessSettings baseline = BusinessSettings.builder()
                    .businessName("Original Cafe")
                    .vatRatePercent(new BigDecimal("12.00"))
                    .build();
            settingsService.save(baseline, admin.id(), admin.username());

            assertThrows(IllegalArgumentException.class, () -> settingsService.save(
                    baseline.toBuilder().businessName("   ").build(), admin.id(), admin.username()));
            assertThrows(IllegalArgumentException.class, () -> settingsService.save(
                    baseline.toBuilder().businessName("").build(), admin.id(), admin.username()));
            assertThrows(IllegalArgumentException.class, () -> settingsService.save(
                    baseline.toBuilder().vatRatePercent(new BigDecimal("-0.01")).build(), admin.id(), admin.username()));
            assertThrows(IllegalArgumentException.class, () -> settingsService.save(
                    baseline.toBuilder().vatRatePercent(new BigDecimal("100.01")).build(), admin.id(), admin.username()));
            assertThrows(IllegalArgumentException.class, () -> settingsService.save(
                    null, admin.id(), admin.username()));
            assertThrows(UnauthorizedException.class, () -> settingsService.save(
                    baseline.toBuilder().businessName("Hacked Cafe").build(), cashier.id(), cashier.username()));

            assertEquals("Original Cafe", settingsService.load().businessName());
            assertEquals(0, new BigDecimal("12.00").compareTo(settingsService.currentVatRatePercent()));

            settingsService.save(baseline.toBuilder().vatRatePercent(BigDecimal.ZERO).build(), admin.id(), admin.username());
            assertEquals(0, BigDecimal.ZERO.compareTo(settingsService.currentVatRatePercent()));
            settingsService.save(baseline.toBuilder().vatRatePercent(new BigDecimal("100")).build(), admin.id(), admin.username());
            assertEquals(0, new BigDecimal("100").compareTo(settingsService.currentVatRatePercent()));
        }
    }

    @Test
    void saveRejectsNumbersOnlyBusinessNameInvalidPhoneExcessVatScaleAndUnsupportedPrinterType() {
        try (HikariDataSource ds = DataSourceProvider.create(new AppConfig(), tempDir)) {
            MigrationRunner.migrate(ds);
            ConnectionManager cm = new ConnectionManager(ds);
            SqliteUserRepository userRepo = new SqliteUserRepository(cm);
            SqliteSettingsRepository settingsRepo = new SqliteSettingsRepository(cm);
            AuditService auditService = new AuditService(new SqliteAuditEventRepository(cm));
            AuthService authService = new AuthService(userRepo, auditService, new AppConfig(), null);
            SettingsService settingsService = new SettingsService(settingsRepo, authService, auditService);

            User admin = userRepo.insert(User.builder()
                    .username("admin")
                    .displayName("Admin")
                    .passwordHash("hash")
                    .role(Role.ADMINISTRATOR)
                    .build());

            BusinessSettings baseline = BusinessSettings.builder()
                    .businessName("Original Cafe")
                    .phone("0917-555-0101")
                    .vatRatePercent(new BigDecimal("12.00"))
                    .printerType("Standard printer")
                    .build();
            settingsService.save(baseline, admin.id(), admin.username());

            assertThrows(IllegalArgumentException.class, () -> settingsService.save(
                    baseline.toBuilder().businessName("12345").build(), admin.id(), admin.username()));
            assertThrows(IllegalArgumentException.class, () -> settingsService.save(
                    baseline.toBuilder().phone("abc").build(), admin.id(), admin.username()));
            assertThrows(IllegalArgumentException.class, () -> settingsService.save(
                    baseline.toBuilder().phone("123").build(), admin.id(), admin.username()));
            assertThrows(IllegalArgumentException.class, () -> settingsService.save(
                    baseline.toBuilder().vatRatePercent(new BigDecimal("12.345")).build(), admin.id(), admin.username()));
            assertThrows(IllegalArgumentException.class, () -> settingsService.save(
                    baseline.toBuilder().printerType("Dot Matrix 9-Pin").build(), admin.id(), admin.username()));
        }
    }

    @Test
    void loadFallsBackToDefaultVatRateWhenStoredValueIsCorrupt() {
        try (HikariDataSource ds = DataSourceProvider.create(new AppConfig(), tempDir)) {
            MigrationRunner.migrate(ds);
            ConnectionManager cm = new ConnectionManager(ds);
            SqliteUserRepository userRepo = new SqliteUserRepository(cm);
            SqliteSettingsRepository settingsRepo = new SqliteSettingsRepository(cm);
            AuditService auditService = new AuditService(new SqliteAuditEventRepository(cm));
            AuthService authService = new AuthService(userRepo, auditService, new AppConfig(), null);
            SettingsService settingsService = new SettingsService(settingsRepo, authService, auditService);

            settingsRepo.set("business.vatRatePercent", "not-a-number");
            assertEquals(0, new BigDecimal("12.00").compareTo(settingsService.load().vatRatePercent()));

            settingsRepo.set("business.vatRatePercent", "12.345");
            assertEquals(0, new BigDecimal("12.00").compareTo(settingsService.load().vatRatePercent()));

            settingsRepo.set("business.vatRatePercent", "-5");
            assertEquals(0, new BigDecimal("12.00").compareTo(settingsService.load().vatRatePercent()));
        }
    }
}
