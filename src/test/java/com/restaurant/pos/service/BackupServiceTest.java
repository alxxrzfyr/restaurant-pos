package com.restaurant.pos.service;

import com.restaurant.pos.config.AppConfig;
import com.restaurant.pos.database.ConnectionManager;
import com.restaurant.pos.database.DataSourceProvider;
import com.restaurant.pos.database.MigrationRunner;
import com.restaurant.pos.exception.UnauthorizedException;
import com.restaurant.pos.model.AuditEvent;
import com.restaurant.pos.model.AuditEventType;
import com.restaurant.pos.model.Category;
import com.restaurant.pos.model.Role;
import com.restaurant.pos.model.User;
import com.restaurant.pos.repository.sqlite.SqliteAuditEventRepository;
import com.restaurant.pos.repository.sqlite.SqliteCategoryRepository;
import com.restaurant.pos.repository.sqlite.SqliteMenuItemRepository;
import com.restaurant.pos.repository.sqlite.SqliteUserRepository;
import com.zaxxer.hikari.HikariDataSource;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BackupServiceTest {

    @TempDir
    Path tempDir;

    @Test
    void nonAdminIsRejectedOnBackupAndRestore() throws Exception {
        Path dbDir = tempDir.resolve("db-unauth");
        Path backupDir = tempDir.resolve("backups-unauth");
        Files.createDirectories(dbDir);
        Files.createDirectories(backupDir);

        try (HikariDataSource ds = DataSourceProvider.create(new AppConfig(), dbDir)) {
            MigrationRunner.migrate(ds);
            ConnectionManager cm = new ConnectionManager(ds);
            SqliteUserRepository userRepo = new SqliteUserRepository(cm);
            SqliteAuditEventRepository auditRepo = new SqliteAuditEventRepository(cm);
            AuditService auditService = new AuditService(auditRepo);
            AuthService authService = new AuthService(userRepo, auditService, new AppConfig(), null);
            BackupService backupService = new BackupService(cm, ds, userRepo, authService, backupDir, auditService);

            User admin = userRepo.insert(User.builder()
                    .username("admin")
                    .displayName("Admin")
                    .passwordHash(authService.hashPassword("admin123".toCharArray()))
                    .role(Role.ADMINISTRATOR)
                    .build());
            User cashier = userRepo.insert(User.builder()
                    .username("cashier1")
                    .displayName("Cashier One")
                    .passwordHash(authService.hashPassword("cashier123".toCharArray()))
                    .role(Role.CASHIER)
                    .build());

            Path validBackup = backupService.backupNow(admin.id(), admin.username());

            assertThrows(UnauthorizedException.class,
                    () -> backupService.backupNow(cashier.id(), cashier.username()));
            assertThrows(UnauthorizedException.class,
                    () -> backupService.restore(validBackup, cashier.id(), cashier.username()));
            assertThrows(IllegalArgumentException.class,
                    () -> backupService.restore(backupDir.resolve("missing.db"), admin.id(), admin.username()));
        }
    }

    @Test
    void adminBackupAndRestoreRestoresPreBackupStateAndLogsRestoreWithoutFkFailure() throws Exception {
        Path dbDir = tempDir.resolve("db-restore");
        Path backupDir = tempDir.resolve("backups-restore");
        Files.createDirectories(dbDir);
        Files.createDirectories(backupDir);

        try (HikariDataSource ds = DataSourceProvider.create(new AppConfig(), dbDir)) {
            MigrationRunner.migrate(ds);
            ConnectionManager cm = new ConnectionManager(ds);
            SqliteUserRepository userRepo = new SqliteUserRepository(cm);
            SqliteCategoryRepository categoryRepo = new SqliteCategoryRepository(cm);
            SqliteMenuItemRepository menuRepo = new SqliteMenuItemRepository(cm);
            SqliteAuditEventRepository auditRepo = new SqliteAuditEventRepository(cm);
            AuditService auditService = new AuditService(auditRepo);
            AuthService authService = new AuthService(userRepo, auditService, new AppConfig(), null);
            CategoryService categoryService = new CategoryService(categoryRepo, menuRepo, authService, auditService);
            UserService userService = new UserService(userRepo, authService, auditService);
            BackupService backupService = new BackupService(cm, ds, userRepo, authService, backupDir, auditService);

            User initialAdmin = userRepo.insert(User.builder()
                    .username("admin")
                    .displayName("Initial Admin")
                    .passwordHash(authService.hashPassword("admin123".toCharArray()))
                    .role(Role.ADMINISTRATOR)
                    .build());
            categoryService.create("PreBackupCategory", 10, initialAdmin.id(), initialAdmin.username());

            Path backupFile = backupService.backupNow(initialAdmin.id(), initialAdmin.username());
            assertTrue(Files.isRegularFile(backupFile));
            assertTrue(Files.size(backupFile) > 0);

            categoryService.create("PostBackupCategory", 11, initialAdmin.id(), initialAdmin.username());
            User laterAdmin = userService.create(
                    "later_admin", "Later Admin", "pass1234".toCharArray(),
                    Role.ADMINISTRATOR, initialAdmin.id(), initialAdmin.username());

            assertTrue(categoryRepo.findAllOrdered().stream()
                    .anyMatch(c -> "PostBackupCategory".equals(c.name())));
            assertTrue(userRepo.findById(laterAdmin.id()).isPresent());

            backupService.restore(backupFile, laterAdmin.id(), laterAdmin.username());

            List<String> categoryNames = categoryRepo.findAllOrdered().stream().map(Category::name).toList();
            assertTrue(categoryNames.contains("PreBackupCategory"));
            assertTrue(categoryNames.stream().noneMatch("PostBackupCategory"::equals));
            assertTrue(userRepo.findByUsername("later_admin").isEmpty());
            assertTrue(userRepo.findById(laterAdmin.id()).isEmpty());

            List<AuditEvent> events = auditRepo.findByDateRange(
                    Instant.EPOCH, Instant.now().plusSeconds(60));
            AuditEvent restoreEvent = events.stream()
                    .filter(e -> e.eventType() == AuditEventType.BACKUP_RESTORED)
                    .findFirst()
                    .orElseThrow();
            assertNull(restoreEvent.userId());
            assertEquals(laterAdmin.username(), restoreEvent.username());
        }
    }
}
