package com.restaurant.pos.service;

import com.restaurant.pos.database.ConnectionManager;
import com.restaurant.pos.database.MigrationRunner;
import com.restaurant.pos.model.AuditEventType;
import com.restaurant.pos.repository.UserRepository;

import javax.sql.DataSource;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Statement;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;

public final class BackupService {

    private static final DateTimeFormatter TIMESTAMP_FORMAT =
            DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss").withZone(ZoneOffset.UTC);

    private final ConnectionManager connectionManager;
    private final DataSource dataSource;
    private final UserRepository userRepository;
    private final AuthService authService;
    private final Path backupDirectory;
    private final AuditService auditService;

    public BackupService(ConnectionManager connectionManager, DataSource dataSource, UserRepository userRepository,
                         AuthService authService, Path backupDirectory, AuditService auditService) {
        this.connectionManager = connectionManager;
        this.dataSource = dataSource;
        this.userRepository = userRepository;
        this.authService = authService;
        this.backupDirectory = backupDirectory;
        this.auditService = auditService;
    }

    public Path backupNow(long actingUserId, String actingUsername) {
        authService.requireAdmin(actingUserId);
        String fileName = "restaurant-pos-" + TIMESTAMP_FORMAT.format(Instant.now()) + ".db";
        Path backupFile = backupDirectory.resolve(fileName);

        connectionManager.execute(connection -> {
            try (Statement stmt = connection.createStatement()) {
                stmt.executeUpdate("backup to " + quote(backupFile));
                return null;
            }
        });

        auditService.record(AuditEventType.BACKUP_CREATED, actingUserId, actingUsername, backupFile.toString());
        return backupFile;
    }

    public void restore(Path backupFile, long actingUserId, String actingUsername) {
        authService.requireAdmin(actingUserId);
        if (backupFile == null || !Files.isRegularFile(backupFile)) {
            throw new IllegalArgumentException("Backup file does not exist or is not a valid file: " + backupFile);
        }
        connectionManager.execute(connection -> {
            try (Statement stmt = connection.createStatement()) {
                stmt.executeUpdate("restore from " + quote(backupFile));
                return null;
            }
        });

        MigrationRunner.migrate(dataSource);

        Long auditUserId = userRepository.findById(actingUserId).isPresent() ? actingUserId : null;
        auditService.record(AuditEventType.BACKUP_RESTORED, auditUserId, actingUsername, backupFile.toString());
    }

    private static String quote(Path path) {
        String value = path.toAbsolutePath().toString();
        if (value.contains("\"")) {
            throw new IllegalArgumentException("Backup path must not contain a double-quote character: " + value);
        }
        return "\"" + value + "\"";
    }
}
