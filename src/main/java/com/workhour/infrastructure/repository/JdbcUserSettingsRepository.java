package com.workhour.infrastructure.repository;

import com.workhour.application.repository.UserSettingsRepository;
import com.workhour.domain.settings.UserSettings;
import com.workhour.infrastructure.database.DatabaseManager;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.DayOfWeek;
import java.util.Currency;
import java.util.Objects;
import java.util.UUID;

public final class JdbcUserSettingsRepository implements UserSettingsRepository {
    private static final String SINGLETON_ID = "default";

    private final DatabaseManager databaseManager;

    public JdbcUserSettingsRepository(DatabaseManager databaseManager) {
        this.databaseManager = Objects.requireNonNull(databaseManager, "databaseManager cannot be null");
        this.databaseManager.initializeSchema();
    }

    @Override
    public UserSettings load() {
        try (Connection connection = databaseManager.openConnection();
             PreparedStatement statement = connection.prepareStatement("""
                     SELECT base_currency, display_currency, money_scale, rate_scale, rounding_mode, week_start_day,
                            backup_folder, auto_backup_before_restore, theme_name,
                            expected_work_minutes_per_day, current_profile_id
                     FROM settings
                     WHERE id = ?
                     LIMIT 1
                     """)) {
            statement.setString(1, SINGLETON_ID);
            try (ResultSet resultSet = statement.executeQuery()) {
                if (!resultSet.next()) {
                    UserSettings defaults = UserSettings.defaults();
                    save(defaults);
                    return defaults;
                }
                String profileId = resultSet.getString("current_profile_id");
                UUID currentProfileId = profileId == null || profileId.isBlank() ? UserSettings.DEFAULT_PROFILE_ID : UUID.fromString(profileId);
                int defaultExpectedMinutes = resultSet.getInt("expected_work_minutes_per_day");
                int effectiveExpectedMinutes = effectiveExpectedMinutes(connection, currentProfileId, defaultExpectedMinutes);
                return new UserSettings(
                        Currency.getInstance(resultSet.getString("base_currency")),
                        Currency.getInstance(resultSet.getString("display_currency")),
                        resultSet.getInt("money_scale"),
                        resultSet.getInt("rate_scale"),
                        resultSet.getString("rounding_mode"),
                        DayOfWeek.valueOf(resultSet.getString("week_start_day")),
                        Path.of(resultSet.getString("backup_folder")),
                        resultSet.getBoolean("auto_backup_before_restore"),
                        resultSet.getString("theme_name"),
                        effectiveExpectedMinutes,
                        currentProfileId
                );
            }
        } catch (SQLException exception) {
            throw new IllegalStateException("Unable to load WorkHour settings.", exception);
        }
    }

    @Override
    public void save(UserSettings settings) {
        Objects.requireNonNull(settings, "settings cannot be null");
        try (Connection connection = databaseManager.openConnection()) {
            boolean previousAutoCommit = connection.getAutoCommit();
            connection.setAutoCommit(false);
            try {
                try (PreparedStatement statement = connection.prepareStatement("""
                        MERGE INTO settings (
                            id, base_currency, display_currency, money_scale, rate_scale, rounding_mode,
                            week_start_day, backup_folder, auto_backup_before_restore, theme_name,
                            expected_work_minutes_per_day, current_profile_id, updated_at
                        ) KEY(id)
                        VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, CURRENT_TIMESTAMP)
                        """)) {
                    statement.setString(1, SINGLETON_ID);
                    statement.setString(2, settings.baseCurrency().getCurrencyCode());
                    statement.setString(3, settings.displayCurrency().getCurrencyCode());
                    statement.setInt(4, settings.moneyScale());
                    statement.setInt(5, settings.rateScale());
                    statement.setString(6, settings.roundingModeName());
                    statement.setString(7, settings.weekStartDay().name());
                    statement.setString(8, settings.backupFolder().toString());
                    statement.setBoolean(9, settings.autoBackupBeforeRestore());
                    statement.setString(10, settings.themeName());
                    statement.setInt(11, settings.expectedWorkMinutesPerDay());
                    statement.setString(12, settings.currentProfileId().toString());
                    statement.executeUpdate();
                }
                writeAuditLog(connection, settings);
                connection.commit();
            } catch (Exception exception) {
                connection.rollback();
                throw exception;
            } finally {
                connection.setAutoCommit(previousAutoCommit);
            }
        } catch (SQLException exception) {
            throw new IllegalStateException("Unable to save WorkHour settings.", exception);
        }
    }

    private int effectiveExpectedMinutes(Connection connection, UUID profileId, int fallback) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                SELECT expected_work_minutes_per_day
                FROM profiles
                WHERE id = ? AND active = TRUE
                LIMIT 1
                """)) {
            statement.setString(1, profileId.toString());
            try (ResultSet resultSet = statement.executeQuery()) {
                if (resultSet.next()) {
                    int value = resultSet.getInt(1);
                    if (value >= 0) {
                        return value;
                    }
                }
            }
        }
        return fallback;
    }

    private void writeAuditLog(Connection connection, UserSettings settings) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                INSERT INTO audit_logs (id, event_type, event_summary, entity_type, entity_id)
                VALUES (?, ?, ?, ?, ?)
                """)) {
            statement.setString(1, UUID.randomUUID().toString());
            statement.setString(2, "SETTINGS_SAVED");
            statement.setString(3, "Settings saved. Base " + settings.baseCurrency().getCurrencyCode()
                    + ", display " + settings.displayCurrency().getCurrencyCode()
                    + ", money scale " + settings.moneyScale()
                    + ", rate scale " + settings.rateScale()
                    + ", expected/day " + settings.expectedWorkDurationText()
                    + ", current profile " + settings.currentProfileId()
                    + ", theme " + settings.themeName()
                    + ", week starts " + settings.weekStartDay() + ".");
            statement.setString(4, "settings");
            statement.setString(5, SINGLETON_ID);
            statement.executeUpdate();
        }
    }
}
