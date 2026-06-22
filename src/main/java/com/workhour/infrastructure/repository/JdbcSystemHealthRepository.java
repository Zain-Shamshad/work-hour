package com.workhour.infrastructure.repository;

import com.workhour.application.repository.SystemHealthRepository;
import com.workhour.domain.diagnostics.HealthCheckResult;
import com.workhour.domain.diagnostics.SystemHealthReport;
import com.workhour.infrastructure.database.DatabaseManager;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

public final class JdbcSystemHealthRepository implements SystemHealthRepository {

    private static final List<String> REQUIRED_TABLES = List.of(
            "work_entries",
            "import_batches",
            "imported_files",
            "import_work_entries",
            "validation_issues",
            "rate_periods",
            "currency_rates",
            "work_tags",
            "holidays",
            "audit_logs",
            "settings"
    );

    private final DatabaseManager databaseManager;

    public JdbcSystemHealthRepository(DatabaseManager databaseManager) {
        this.databaseManager = Objects.requireNonNull(databaseManager, "databaseManager cannot be null");
        this.databaseManager.initializeSchema();
    }

    @Override
    public SystemHealthReport runChecks() {
        List<HealthCheckResult> checks = new ArrayList<>();
        checkJavaRuntime(checks);
        checkDatabaseConnectionAndSchema(checks);
        checkSettingsRow(checks);
        checkDefaultTags(checks);
        checkWorkEntryIntegrity(checks);
        checkBackupFolder(checks);
        return new SystemHealthReport(LocalDateTime.now(), checks);
    }

    private void checkJavaRuntime(List<HealthCheckResult> checks) {
        int feature = Runtime.version().feature();
        if (feature >= 17) {
            checks.add(HealthCheckResult.pass("Java runtime", "Running Java " + Runtime.version() + "."));
        } else {
            checks.add(HealthCheckResult.fail(
                    "Java runtime",
                    "Running Java " + Runtime.version() + ", but WorkHour requires Java 17 or newer.",
                    "Install Java 17+ and start WorkHour again."
            ));
        }
    }

    private void checkDatabaseConnectionAndSchema(List<HealthCheckResult> checks) {
        try (Connection connection = databaseManager.openConnection()) {
            checks.add(HealthCheckResult.pass("Database connection", "Connected to " + databaseManager.databaseFilePath() + "."));
            DatabaseMetaData metaData = connection.getMetaData();
            List<String> missingTables = new ArrayList<>();
            for (String table : REQUIRED_TABLES) {
                if (!tableExists(metaData, table)) {
                    missingTables.add(table);
                }
            }
            if (missingTables.isEmpty()) {
                checks.add(HealthCheckResult.pass("Database schema", "All required tables exist."));
            } else {
                checks.add(HealthCheckResult.fail(
                        "Database schema",
                        "Missing tables: " + String.join(", ", missingTables),
                        "Close the app, back up the database folder, and restart WorkHour so schema initialization can run."
                ));
            }
        } catch (SQLException exception) {
            checks.add(HealthCheckResult.fail(
                    "Database connection",
                    exception.getMessage(),
                    "Check file permissions for the .workhour folder or restore from a known-good backup."
            ));
        }
    }

    private boolean tableExists(DatabaseMetaData metaData, String tableName) throws SQLException {
        try (ResultSet resultSet = metaData.getTables(null, null, tableName, new String[]{"TABLE"})) {
            if (resultSet.next()) {
                return true;
            }
        }
        try (ResultSet resultSet = metaData.getTables(null, null, tableName.toUpperCase(Locale.ROOT), new String[]{"TABLE"})) {
            return resultSet.next();
        }
    }

    private void checkSettingsRow(List<HealthCheckResult> checks) {
        try (Connection connection = databaseManager.openConnection(); Statement statement = connection.createStatement()) {
            try (ResultSet resultSet = statement.executeQuery("SELECT COUNT(*) FROM settings WHERE id = 'default'")) {
                resultSet.next();
                if (resultSet.getInt(1) == 1) {
                    checks.add(HealthCheckResult.pass("Default settings", "The default settings row exists."));
                } else {
                    checks.add(HealthCheckResult.fail(
                            "Default settings",
                            "The settings table does not contain exactly one default row.",
                            "Open Settings and save once, or restart WorkHour to allow default seeding."
                    ));
                }
            }
        } catch (SQLException exception) {
            checks.add(HealthCheckResult.fail("Default settings", exception.getMessage(), "Restart WorkHour or restore from backup."));
        }
    }

    private void checkDefaultTags(List<HealthCheckResult> checks) {
        try (Connection connection = databaseManager.openConnection(); Statement statement = connection.createStatement()) {
            try (ResultSet resultSet = statement.executeQuery("SELECT COUNT(*) FROM work_tags WHERE active = TRUE")) {
                resultSet.next();
                int activeTags = resultSet.getInt(1);
                if (activeTags >= 8) {
                    checks.add(HealthCheckResult.pass("Default tags", activeTags + " active tag(s) are available."));
                } else {
                    checks.add(HealthCheckResult.warning(
                            "Default tags",
                            "Only " + activeTags + " active tag(s) are available.",
                            "Open Tags and add or reactivate Paid Holiday, Double Pay, Weekend Work, Sick Leave, and other standard tags."
                    ));
                }
            }
        } catch (SQLException exception) {
            checks.add(HealthCheckResult.fail("Default tags", exception.getMessage(), "Restart WorkHour or restore from backup."));
        }
    }

    private void checkWorkEntryIntegrity(List<HealthCheckResult> checks) {
        try (Connection connection = databaseManager.openConnection(); Statement statement = connection.createStatement()) {
            int negativeDurations = firstInt(statement, "SELECT COUNT(*) FROM work_entries WHERE duration_minutes < 0");
            if (negativeDurations == 0) {
                checks.add(HealthCheckResult.pass("Work entry durations", "No negative durations found."));
            } else {
                checks.add(HealthCheckResult.fail(
                        "Work entry durations",
                        negativeDurations + " work entr" + (negativeDurations == 1 ? "y has" : "ies have") + " negative duration.",
                        "Review affected records before running payroll reports."
                ));
            }

            int duplicateActiveDates = firstInt(statement, """
                    SELECT COUNT(*) FROM (
                        SELECT work_date
                        FROM work_entries
                        WHERE active = TRUE
                        GROUP BY work_date
                        HAVING COUNT(*) > 1
                    ) duplicates
                    """);
            if (duplicateActiveDates == 0) {
                checks.add(HealthCheckResult.pass("Active date versions", "No duplicate active work dates found."));
            } else {
                checks.add(HealthCheckResult.warning(
                        "Active date versions",
                        duplicateActiveDates + " date(s) have multiple active entries.",
                        "This may be valid when you intentionally used Keep both as version; verify payroll totals before export."
                ));
            }

            BigDecimal missingRates = firstBigDecimal(statement, """
                    SELECT COUNT(*)
                    FROM work_entries e
                    WHERE e.active = TRUE
                      AND e.duration_minutes > 0
                      AND NOT EXISTS (
                        SELECT 1 FROM rate_periods r
                        WHERE r.active = TRUE
                          AND r.effective_from <= e.work_date
                          AND (r.effective_to IS NULL OR r.effective_to >= e.work_date)
                      )
                    """);
            if (missingRates.intValue() == 0) {
                checks.add(HealthCheckResult.pass("Payroll rate coverage", "Every active positive-duration entry has a matching rate period."));
            } else {
                checks.add(HealthCheckResult.warning(
                        "Payroll rate coverage",
                        missingRates.intValue() + " active positive-duration entr" + (missingRates.intValue() == 1 ? "y has" : "ies have") + " no matching rate period.",
                        "Open Rates and add an effective-date hourly rate before calculating payroll."
                ));
            }
        } catch (SQLException exception) {
            checks.add(HealthCheckResult.fail("Work entry integrity", exception.getMessage(), "Run Backup, then inspect or restore the local database."));
        }
    }

    private int firstInt(Statement statement, String sql) throws SQLException {
        try (ResultSet resultSet = statement.executeQuery(sql)) {
            resultSet.next();
            return resultSet.getInt(1);
        }
    }

    private BigDecimal firstBigDecimal(Statement statement, String sql) throws SQLException {
        try (ResultSet resultSet = statement.executeQuery(sql)) {
            resultSet.next();
            return resultSet.getBigDecimal(1);
        }
    }

    private void checkBackupFolder(List<HealthCheckResult> checks) {
        Path backupFolder = loadConfiguredBackupFolder();
        try {
            Files.createDirectories(backupFolder);
            if (Files.isWritable(backupFolder)) {
                checks.add(HealthCheckResult.pass("Backup folder", "Writable backup folder: " + backupFolder));
            } else {
                checks.add(HealthCheckResult.warning(
                        "Backup folder",
                        "Backup folder is not writable: " + backupFolder,
                        "Choose a writable folder in Settings before relying on backups."
                ));
            }
        } catch (IOException exception) {
            checks.add(HealthCheckResult.fail(
                    "Backup folder",
                    exception.getMessage(),
                    "Create the backup folder manually or choose another folder in Settings."
            ));
        }
    }

    private Path loadConfiguredBackupFolder() {
        try (Connection connection = databaseManager.openConnection(); Statement statement = connection.createStatement()) {
            try (ResultSet resultSet = statement.executeQuery("SELECT backup_folder FROM settings WHERE id = 'default'")) {
                if (resultSet.next() && resultSet.getString(1) != null && !resultSet.getString(1).isBlank()) {
                    return Path.of(resultSet.getString(1)).toAbsolutePath().normalize();
                }
            }
        } catch (SQLException ignored) {
            // The settings check will report this separately. Fall back to the default backup path for this check.
        }
        return Path.of(System.getProperty("user.home", "."), ".workhour", "backups").toAbsolutePath().normalize();
    }
}
