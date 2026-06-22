package com.workhour.infrastructure.database;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Objects;

public final class DatabaseManager {

    private static final Logger LOGGER = LoggerFactory.getLogger(DatabaseManager.class);

    private final String jdbcUrl;
    private final Path databaseFileBasePath;

    public DatabaseManager(String databaseFilePath) {
        Objects.requireNonNull(databaseFilePath, "databaseFilePath cannot be null");
        ensureParentFolderExists(databaseFilePath);
        this.databaseFileBasePath = Path.of(databaseFilePath).toAbsolutePath().normalize();
        this.jdbcUrl = "jdbc:h2:file:" + databaseFileBasePath + ";AUTO_SERVER=TRUE;MODE=REGULAR;DATABASE_TO_UPPER=false";
    }

    public static DatabaseManager defaultDatabase() {
        String userHome = System.getProperty("user.home", ".");
        Path databaseBasePath = Path.of(userHome, ".workhour", "workhour");
        return new DatabaseManager(databaseBasePath.toString());
    }

    public Path databaseFileBasePath() {
        return databaseFileBasePath;
    }

    public Path databaseFilePath() {
        return Path.of(databaseFileBasePath.toString() + ".mv.db");
    }

    public Path databaseFolder() {
        Path parent = databaseFileBasePath.getParent();
        return parent == null ? Path.of(".").toAbsolutePath().normalize() : parent;
    }

    public Connection openConnection() throws SQLException {
        LOGGER.debug("Opening database connection: {}", jdbcUrl);
        return DriverManager.getConnection(jdbcUrl);
    }

    public void initializeSchema() {
        try (Connection connection = openConnection(); Statement statement = connection.createStatement()) {
            createProfilesTable(statement);
            statement.execute("""
                    CREATE TABLE IF NOT EXISTS work_entries (
                        id VARCHAR(36) PRIMARY KEY,
                        profile_id VARCHAR(36) NOT NULL DEFAULT '00000000-0000-0000-0000-000000000001',
                        work_date DATE NOT NULL,
                        day_type VARCHAR(60) NOT NULL,
                        duration_minutes INTEGER NOT NULL,
                        tags CLOB,
                        notes CLOB,
                        raw_imported_value CLOB,
                        entry_version INTEGER NOT NULL DEFAULT 1,
                        source_import_entry_id VARCHAR(36),
                        import_conflict_strategy VARCHAR(80),
                        active BOOLEAN NOT NULL DEFAULT TRUE,
                        created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
                        updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
                    )
                    """);

            migrateWorkEntriesForConflictVersions(statement);
            migrateProfileAwareTables(statement);

            statement.execute("""
                    CREATE INDEX IF NOT EXISTS idx_work_entries_profile_work_date
                    ON work_entries(profile_id, work_date)
                    """);

            statement.execute("""
                    CREATE TABLE IF NOT EXISTS import_batches (
                        id VARCHAR(36) PRIMARY KEY,
                        root_folder CLOB NOT NULL,
                        status VARCHAR(40) NOT NULL,
                        total_files INTEGER NOT NULL,
                        total_entries INTEGER NOT NULL,
                        created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
                    )
                    """);

            statement.execute("""
                    CREATE TABLE IF NOT EXISTS imported_files (
                        id VARCHAR(36) PRIMARY KEY,
                        batch_id VARCHAR(36) NOT NULL,
                        source_path CLOB NOT NULL,
                        source_path_key VARCHAR(900) NOT NULL,
                        source_file_name VARCHAR(255) NOT NULL,
                        file_hash VARCHAR(64) NOT NULL,
                        parser_status VARCHAR(40) NOT NULL,
                        draft_decision VARCHAR(60) NOT NULL,
                        declared_start_date DATE,
                        declared_end_date DATE,
                        calculated_total_minutes INTEGER NOT NULL,
                        declared_total_minutes INTEGER,
                        raw_text CLOB,
                        created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
                        CONSTRAINT fk_imported_files_batch FOREIGN KEY (batch_id) REFERENCES import_batches(id),
                        CONSTRAINT uq_imported_file_source_hash UNIQUE (source_path_key, file_hash)
                    )
                    """);

            statement.execute("""
                    CREATE TABLE IF NOT EXISTS import_work_entries (
                        id VARCHAR(36) PRIMARY KEY,
                        imported_file_id VARCHAR(36) NOT NULL,
                        batch_id VARCHAR(36) NOT NULL,
                        work_date DATE NOT NULL,
                        day_of_week VARCHAR(20) NOT NULL,
                        day_type VARCHAR(60) NOT NULL,
                        daily_minutes INTEGER NOT NULL,
                        cumulative_minutes INTEGER,
                        raw_weekday_label VARCHAR(80),
                        normalized_weekday_label VARCHAR(80),
                        tags CLOB,
                        notes CLOB,
                        raw_line CLOB,
                        save_status VARCHAR(60) NOT NULL,
                        created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
                        CONSTRAINT fk_import_work_entries_file FOREIGN KEY (imported_file_id) REFERENCES imported_files(id),
                        CONSTRAINT fk_import_work_entries_batch FOREIGN KEY (batch_id) REFERENCES import_batches(id)
                    )
                    """);

            statement.execute("""
                    CREATE TABLE IF NOT EXISTS validation_issues (
                        id VARCHAR(36) PRIMARY KEY,
                        batch_id VARCHAR(36),
                        imported_file_id VARCHAR(36),
                        severity VARCHAR(20) NOT NULL,
                        code VARCHAR(120) NOT NULL,
                        field_name CLOB,
                        message CLOB NOT NULL,
                        created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
                        CONSTRAINT fk_validation_issues_batch FOREIGN KEY (batch_id) REFERENCES import_batches(id),
                        CONSTRAINT fk_validation_issues_file FOREIGN KEY (imported_file_id) REFERENCES imported_files(id)
                    )
                    """);



            statement.execute("""
                    CREATE TABLE IF NOT EXISTS rate_periods (
                        id VARCHAR(36) PRIMARY KEY,
                        effective_from DATE NOT NULL,
                        effective_to DATE,
                        hourly_rate DECIMAL(19, 6) NOT NULL,
                        currency_code VARCHAR(3) NOT NULL,
                        notes CLOB,
                        active BOOLEAN NOT NULL DEFAULT TRUE,
                        created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
                        updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
                    )
                    """);

            statement.execute("""
                    CREATE INDEX IF NOT EXISTS idx_rate_periods_effective
                    ON rate_periods(effective_from, effective_to, active)
                    """);

            statement.execute("""
                    CREATE TABLE IF NOT EXISTS currency_rates (
                        id VARCHAR(36) PRIMARY KEY,
                        from_currency VARCHAR(3) NOT NULL,
                        to_currency VARCHAR(3) NOT NULL,
                        conversion_rate DECIMAL(19, 8) NOT NULL,
                        effective_from DATE NOT NULL,
                        notes CLOB,
                        active BOOLEAN NOT NULL DEFAULT TRUE,
                        created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
                        updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
                    )
                    """);

            statement.execute("""
                    CREATE INDEX IF NOT EXISTS idx_currency_rates_lookup
                    ON currency_rates(from_currency, to_currency, effective_from, active)
                    """);

            statement.execute("""
                    CREATE TABLE IF NOT EXISTS work_tags (
                        id VARCHAR(36) PRIMARY KEY,
                        name VARCHAR(120) NOT NULL,
                        default_day_type VARCHAR(60) NOT NULL,
                        paid_by_default BOOLEAN NOT NULL DEFAULT TRUE,
                        pay_multiplier DECIMAL(10, 2) NOT NULL DEFAULT 1.00,
                        color_hex VARCHAR(20) NOT NULL DEFAULT '#607D8B',
                        notes CLOB,
                        active BOOLEAN NOT NULL DEFAULT TRUE,
                        created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
                        updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
                    )
                    """);

            statement.execute("""
                    CREATE INDEX IF NOT EXISTS idx_work_tags_name_active
                    ON work_tags(name, active)
                    """);

            seedDefaultTags(statement);

            statement.execute("""
                    CREATE TABLE IF NOT EXISTS holidays (
                        id VARCHAR(36) PRIMARY KEY,
                        holiday_date DATE NOT NULL,
                        name VARCHAR(180) NOT NULL,
                        day_type VARCHAR(60) NOT NULL,
                        paid_minutes INTEGER NOT NULL DEFAULT 0,
                        tags CLOB,
                        notes CLOB,
                        active BOOLEAN NOT NULL DEFAULT TRUE,
                        created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
                        updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
                    )
                    """);

            statement.execute("""
                    CREATE INDEX IF NOT EXISTS idx_holidays_date_active
                    ON holidays(holiday_date, active)
                    """);

            statement.execute("""
                    CREATE TABLE IF NOT EXISTS audit_logs (
                        id VARCHAR(36) PRIMARY KEY,
                        event_type VARCHAR(80) NOT NULL,
                        event_summary CLOB NOT NULL,
                        entity_type VARCHAR(80),
                        entity_id VARCHAR(36),
                        created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
                    )
                    """);


            statement.execute("""
                    CREATE TABLE IF NOT EXISTS record_attachments (
                        id VARCHAR(36) PRIMARY KEY,
                        profile_id VARCHAR(36) NOT NULL DEFAULT '00000000-0000-0000-0000-000000000001',
                        period_type VARCHAR(40) NOT NULL,
                        period_start DATE NOT NULL,
                        period_end DATE NOT NULL,
                        document_type VARCHAR(80) NOT NULL,
                        file_path CLOB NOT NULL,
                        description CLOB,
                        created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
                    )
                    """);

            statement.execute("""
                    CREATE INDEX IF NOT EXISTS idx_record_attachments_profile_period
                    ON record_attachments(profile_id, period_start, period_end)
                    """);

            statement.execute("""
                    CREATE TABLE IF NOT EXISTS settings (
                        id VARCHAR(40) PRIMARY KEY,
                        base_currency VARCHAR(3) NOT NULL DEFAULT 'USD',
                        display_currency VARCHAR(3) NOT NULL DEFAULT 'GBP',
                        money_scale INTEGER NOT NULL DEFAULT 2,
                        rounding_mode VARCHAR(40) NOT NULL DEFAULT 'HALF_UP',
                        week_start_day VARCHAR(20) NOT NULL DEFAULT 'MONDAY',
                        backup_folder CLOB NOT NULL,
                        auto_backup_before_restore BOOLEAN NOT NULL DEFAULT TRUE,
                        theme_name VARCHAR(40) NOT NULL DEFAULT 'DARK',
                        expected_work_minutes_per_day INTEGER NOT NULL DEFAULT 480,
                        rate_scale INTEGER NOT NULL DEFAULT 4,
                        current_profile_id VARCHAR(36) NOT NULL DEFAULT '00000000-0000-0000-0000-000000000001',
                        updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
                    )
                    """);

            migrateSettingsColumns(statement);
            seedDefaultSettings(statement);

            LOGGER.info("WorkHour database schema is ready.");
        } catch (SQLException exception) {
            throw new IllegalStateException("Unable to initialize WorkHour database schema.", exception);
        }
    }

    private void createProfilesTable(Statement statement) throws SQLException {
        statement.execute("""
                CREATE TABLE IF NOT EXISTS profiles (
                    id VARCHAR(36) PRIMARY KEY,
                    display_name VARCHAR(160) NOT NULL,
                    role VARCHAR(160) NOT NULL DEFAULT '',
                    areas_of_expertise CLOB,
                    skill_sets CLOB,
                    profile_picture_path CLOB,
                    age INTEGER,
                    gender VARCHAR(80) NOT NULL DEFAULT '',
                    employee_code VARCHAR(120) NOT NULL DEFAULT '',
                    work_email VARCHAR(255) NOT NULL DEFAULT '',
                    personal_email VARCHAR(255) NOT NULL DEFAULT '',
                    work_phone VARCHAR(120) NOT NULL DEFAULT '',
                    personal_phone VARCHAR(120) NOT NULL DEFAULT '',
                    linkedin_url CLOB,
                    temporary_address CLOB,
                    permanent_address CLOB,
                    additional_details CLOB,
                    expected_work_minutes_per_day INTEGER NOT NULL DEFAULT 480,
                    notes CLOB,
                    active BOOLEAN NOT NULL DEFAULT TRUE,
                    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
                    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
                )
                """);
        // Existing databases may already have a smaller profiles table from an older build.
        // Migrate columns before seeding rows that reference the newer profile fields.
        migrateProfileColumns(statement);

        statement.execute("""
                INSERT INTO profiles (id, display_name, role, employee_code, expected_work_minutes_per_day, notes, active)
                SELECT '00000000-0000-0000-0000-000000000001', 'Default Profile', 'Worker', 'EMP-001', 480, 'Initial single-person profile.', TRUE
                WHERE NOT EXISTS (SELECT 1 FROM profiles WHERE id = '00000000-0000-0000-0000-000000000001')
                """);
    }

    private void migrateProfileColumns(Statement statement) throws SQLException {
        statement.execute("ALTER TABLE profiles ADD COLUMN IF NOT EXISTS role VARCHAR(160) NOT NULL DEFAULT ''");
        statement.execute("ALTER TABLE profiles ADD COLUMN IF NOT EXISTS areas_of_expertise CLOB");
        statement.execute("ALTER TABLE profiles ADD COLUMN IF NOT EXISTS skill_sets CLOB");
        statement.execute("ALTER TABLE profiles ADD COLUMN IF NOT EXISTS profile_picture_path CLOB");
        statement.execute("ALTER TABLE profiles ADD COLUMN IF NOT EXISTS age INTEGER");
        statement.execute("ALTER TABLE profiles ADD COLUMN IF NOT EXISTS gender VARCHAR(80) NOT NULL DEFAULT ''");
        statement.execute("ALTER TABLE profiles ADD COLUMN IF NOT EXISTS employee_code VARCHAR(120) NOT NULL DEFAULT ''");
        statement.execute("ALTER TABLE profiles ADD COLUMN IF NOT EXISTS work_email VARCHAR(255) NOT NULL DEFAULT ''");
        statement.execute("ALTER TABLE profiles ADD COLUMN IF NOT EXISTS personal_email VARCHAR(255) NOT NULL DEFAULT ''");
        statement.execute("ALTER TABLE profiles ADD COLUMN IF NOT EXISTS work_phone VARCHAR(120) NOT NULL DEFAULT ''");
        statement.execute("ALTER TABLE profiles ADD COLUMN IF NOT EXISTS personal_phone VARCHAR(120) NOT NULL DEFAULT ''");
        statement.execute("ALTER TABLE profiles ADD COLUMN IF NOT EXISTS linkedin_url CLOB");
        statement.execute("ALTER TABLE profiles ADD COLUMN IF NOT EXISTS temporary_address CLOB");
        statement.execute("ALTER TABLE profiles ADD COLUMN IF NOT EXISTS permanent_address CLOB");
        statement.execute("ALTER TABLE profiles ADD COLUMN IF NOT EXISTS additional_details CLOB");
        statement.execute("ALTER TABLE profiles ADD COLUMN IF NOT EXISTS expected_work_minutes_per_day INTEGER NOT NULL DEFAULT 480");
    }

    private void migrateProfileAwareTables(Statement statement) throws SQLException {
        migrateProfileColumns(statement);
        statement.execute("""
                ALTER TABLE work_entries ADD COLUMN IF NOT EXISTS profile_id VARCHAR(36) NOT NULL DEFAULT '00000000-0000-0000-0000-000000000001'
                """);
        statement.execute("""
                UPDATE work_entries
                SET profile_id = '00000000-0000-0000-0000-000000000001'
                WHERE profile_id IS NULL OR profile_id = ''
                """);
    }

    private void migrateSettingsColumns(Statement statement) throws SQLException {
        statement.execute("""
                ALTER TABLE settings ADD COLUMN IF NOT EXISTS expected_work_minutes_per_day INTEGER NOT NULL DEFAULT 480
                """);
        statement.execute("""
                ALTER TABLE settings ADD COLUMN IF NOT EXISTS rate_scale INTEGER NOT NULL DEFAULT 4
                """);
        statement.execute("""
                ALTER TABLE settings ADD COLUMN IF NOT EXISTS current_profile_id VARCHAR(36) NOT NULL DEFAULT '00000000-0000-0000-0000-000000000001'
                """);
        statement.execute("""
                UPDATE settings SET theme_name = 'DARK' WHERE theme_name IS NULL OR theme_name = ''
                """);
    }

    private void seedDefaultSettings(Statement statement) throws SQLException {
        String backupFolder = Path.of(System.getProperty("user.home", "."), ".workhour", "backups").toAbsolutePath().normalize().toString();
        statement.execute("""
                INSERT INTO settings (id, base_currency, display_currency, money_scale, rate_scale, rounding_mode, week_start_day, backup_folder, auto_backup_before_restore, theme_name, expected_work_minutes_per_day, current_profile_id)
                SELECT 'default', 'USD', 'GBP', 2, 4, 'HALF_UP', 'MONDAY', '%s', TRUE, 'DARK', 480, '00000000-0000-0000-0000-000000000001'
                WHERE NOT EXISTS (SELECT 1 FROM settings WHERE id = 'default')
                """.formatted(escapeSql(backupFolder)));
    }


    private void seedDefaultTags(Statement statement) throws SQLException {
        insertDefaultTag(statement, "00000000-0000-0000-0000-000000000101", "Paid Holiday", "PAID_HOLIDAY", true, "1.00", "#4CAF50", "Default paid holiday tag.");
        insertDefaultTag(statement, "00000000-0000-0000-0000-000000000102", "Fatherhood Leave", "FATHERHOOD_LEAVE", true, "1.00", "#03A9F4", "Default fatherhood leave tag.");
        insertDefaultTag(statement, "00000000-0000-0000-0000-000000000103", "Gift Leave", "GIFT_DAY_OFF", true, "1.00", "#9C27B0", "Default gift leave tag.");
        insertDefaultTag(statement, "00000000-0000-0000-0000-000000000104", "Sick Leave", "SICK_LEAVE", true, "1.00", "#FF9800", "Default sick leave tag.");
        insertDefaultTag(statement, "00000000-0000-0000-0000-000000000105", "Weekend Work", "WEEKEND_WORKED", true, "1.00", "#795548", "Default weekend work tag.");
        insertDefaultTag(statement, "00000000-0000-0000-0000-000000000106", "Double Pay", "EXCEPTION_DAY", true, "2.00", "#F44336", "Double-pay multiplier tag.");
        insertDefaultTag(statement, "00000000-0000-0000-0000-000000000107", "Manual Adjustment", "MANUAL_ADJUSTMENT", true, "1.00", "#607D8B", "Manual payroll adjustment tag.");
        insertDefaultTag(statement, "00000000-0000-0000-0000-000000000108", "Overtime", "NORMAL_WORK_DAY", true, "1.00", "#3F51B5", "Overtime tracking tag.");
    }

    private void insertDefaultTag(
            Statement statement,
            String id,
            String name,
            String dayType,
            boolean paidByDefault,
            String multiplier,
            String color,
            String notes
    ) throws SQLException {
        String sql = """
                INSERT INTO work_tags (id, name, default_day_type, paid_by_default, pay_multiplier, color_hex, notes, active)
                SELECT '%s', '%s', '%s', %s, %s, '%s', '%s', TRUE
                WHERE NOT EXISTS (SELECT 1 FROM work_tags WHERE LOWER(name) = LOWER('%s'))
                """.formatted(
                escapeSql(id),
                escapeSql(name),
                escapeSql(dayType),
                paidByDefault ? "TRUE" : "FALSE",
                multiplier,
                escapeSql(color),
                escapeSql(notes),
                escapeSql(name)
        );
        statement.execute(sql);
    }

    private String escapeSql(String value) {
        return value.replace("'", "''");
    }

    private void migrateWorkEntriesForConflictVersions(Statement statement) throws SQLException {
        statement.execute("""
                ALTER TABLE work_entries ADD COLUMN IF NOT EXISTS entry_version INTEGER NOT NULL DEFAULT 1
                """);
        statement.execute("""
                ALTER TABLE work_entries ADD COLUMN IF NOT EXISTS source_import_entry_id VARCHAR(36)
                """);
        statement.execute("""
                ALTER TABLE work_entries ADD COLUMN IF NOT EXISTS import_conflict_strategy VARCHAR(80)
                """);
        statement.execute("""
                ALTER TABLE work_entries ADD COLUMN IF NOT EXISTS active BOOLEAN NOT NULL DEFAULT TRUE
                """);
    }

    private void ensureParentFolderExists(String databaseFilePath) {
        Path parent = Path.of(databaseFilePath).toAbsolutePath().normalize().getParent();
        if (parent == null) {
            return;
        }

        try {
            Files.createDirectories(parent);
        } catch (IOException exception) {
            throw new IllegalStateException("Unable to create database folder: " + parent, exception);
        }
    }
}
