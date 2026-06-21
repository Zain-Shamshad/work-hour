package com.workhour.infrastructure.backup;

import com.workhour.application.repository.DatabaseBackupRepository;
import com.workhour.domain.backup.DatabaseBackupResult;
import com.workhour.domain.backup.DatabaseRestoreResult;
import com.workhour.infrastructure.database.DatabaseManager;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Objects;
import java.util.UUID;

public final class H2DatabaseBackupRepository implements DatabaseBackupRepository {
    private static final DateTimeFormatter FILE_TIMESTAMP = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss");

    private final DatabaseManager databaseManager;

    public H2DatabaseBackupRepository(DatabaseManager databaseManager) {
        this.databaseManager = Objects.requireNonNull(databaseManager, "databaseManager cannot be null");
        this.databaseManager.initializeSchema();
    }

    @Override
    public DatabaseBackupResult createSqlBackup(Path backupPath) {
        Path target = normalizeBackupPath(backupPath);
        try {
            Files.createDirectories(target.getParent());
            try (Connection connection = databaseManager.openConnection(); Statement statement = connection.createStatement()) {
                statement.execute("SCRIPT TO '" + escapeSqlPath(target) + "'");
                writeAuditLog(connection, "DATABASE_BACKUP_CREATED", "Created SQL database backup at " + target + ".", "backup", null);
            }
            return new DatabaseBackupResult(true, target, "Database backup created successfully.", LocalDateTime.now());
        } catch (SQLException | IOException exception) {
            throw new IllegalStateException("Unable to create database backup at " + target + ".", exception);
        }
    }

    @Override
    public DatabaseRestoreResult restoreSqlBackup(Path backupPath) {
        Path source = normalizeExistingSqlBackup(backupPath);
        Path safetyBackup = defaultBackupFolder().resolve("pre-restore-safety-" + FILE_TIMESTAMP.format(LocalDateTime.now()) + ".sql");
        createSqlBackup(safetyBackup);

        try (Connection connection = databaseManager.openConnection(); Statement statement = connection.createStatement()) {
            statement.execute("DROP ALL OBJECTS");
            statement.execute("RUNSCRIPT FROM '" + escapeSqlPath(source) + "'");
        } catch (SQLException exception) {
            throw new IllegalStateException("Restore failed. A pre-restore safety backup was created at " + safetyBackup + ".", exception);
        }

        databaseManager.initializeSchema();
        try (Connection connection = databaseManager.openConnection()) {
            writeAuditLog(connection, "DATABASE_RESTORED", "Restored database from " + source + ". Safety backup: " + safetyBackup + ".", "backup", null);
        } catch (SQLException exception) {
            throw new IllegalStateException("Database was restored, but audit logging failed.", exception);
        }

        return new DatabaseRestoreResult(true, source, safetyBackup, "Database restored successfully.", LocalDateTime.now());
    }

    @Override
    public Path defaultBackupFolder() {
        return databaseManager.databaseFolder().resolve("backups").toAbsolutePath().normalize();
    }

    @Override
    public String databaseDescription() {
        return databaseManager.databaseFilePath().toString();
    }

    private Path normalizeBackupPath(Path backupPath) {
        Path target = backupPath == null ? defaultBackupFolder().resolve("workhour-backup-" + FILE_TIMESTAMP.format(LocalDateTime.now()) + ".sql") : backupPath;
        target = target.toAbsolutePath().normalize();
        String fileName = target.getFileName().toString().toLowerCase();
        if (!fileName.endsWith(".sql")) {
            target = target.resolveSibling(target.getFileName() + ".sql");
        }
        return target;
    }

    private Path normalizeExistingSqlBackup(Path backupPath) {
        if (backupPath == null) {
            throw new IllegalArgumentException("Select a SQL backup file first.");
        }
        Path source = backupPath.toAbsolutePath().normalize();
        if (!Files.exists(source)) {
            throw new IllegalArgumentException("Backup file does not exist: " + source);
        }
        if (!source.getFileName().toString().toLowerCase().endsWith(".sql")) {
            throw new IllegalArgumentException("Only WorkHour .sql backup files can be restored by this screen.");
        }
        return source;
    }

    private String escapeSqlPath(Path path) {
        return path.toString().replace("'", "''").replace("\\", "/");
    }

    private void writeAuditLog(Connection connection, String eventType, String summary, String entityType, String entityId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                INSERT INTO audit_logs (id, event_type, event_summary, entity_type, entity_id)
                VALUES (?, ?, ?, ?, ?)
                """)) {
            statement.setString(1, UUID.randomUUID().toString());
            statement.setString(2, eventType);
            statement.setString(3, summary);
            statement.setString(4, entityType);
            statement.setString(5, entityId);
            statement.executeUpdate();
        }
    }
}
