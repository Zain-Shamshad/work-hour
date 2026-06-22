package com.workhour.infrastructure.repository;

import com.workhour.application.repository.WorkEntryRepository;
import com.workhour.domain.model.DayType;
import com.workhour.domain.model.WorkEntry;
import com.workhour.domain.settings.UserSettings;
import com.workhour.domain.value.WorkDuration;
import com.workhour.infrastructure.database.DatabaseManager;

import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Arrays;
import java.util.Comparator;
import java.time.LocalDate;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

public final class JdbcWorkEntryRepository implements WorkEntryRepository {

    private final DatabaseManager databaseManager;

    public JdbcWorkEntryRepository(DatabaseManager databaseManager) {
        this.databaseManager = Objects.requireNonNull(databaseManager, "databaseManager cannot be null");
        this.databaseManager.initializeSchema();
    }

    @Override
    public Optional<WorkEntry> findById(UUID id) {
        Objects.requireNonNull(id, "id cannot be null");
        try (Connection connection = databaseManager.openConnection();
             PreparedStatement statement = connection.prepareStatement("""
                     SELECT id, work_date, day_type, duration_minutes, tags, notes, raw_imported_value
                     FROM work_entries
                     WHERE id = ? AND profile_id = ?
                     LIMIT 1
                     """)) {
            statement.setString(1, id.toString());
            statement.setString(2, currentProfileId(connection));
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next() ? Optional.of(mapWorkEntry(resultSet)) : Optional.empty();
            }
        } catch (SQLException exception) {
            throw new IllegalStateException("Unable to find work entry by id " + id + ".", exception);
        }
    }

    @Override
    public Optional<WorkEntry> findByWorkDate(LocalDate workDate) {
        return findActiveByWorkDate(workDate);
    }

    @Override
    public Optional<WorkEntry> findActiveByWorkDate(LocalDate workDate) {
        Objects.requireNonNull(workDate, "workDate cannot be null");
        try (Connection connection = databaseManager.openConnection();
             PreparedStatement statement = connection.prepareStatement("""
                     SELECT id, work_date, day_type, duration_minutes, tags, notes, raw_imported_value
                     FROM work_entries
                     WHERE profile_id = ? AND work_date = ? AND active = TRUE
                     ORDER BY entry_version DESC, updated_at DESC, created_at DESC
                     LIMIT 1
                     """)) {
            statement.setString(1, currentProfileId(connection));
            statement.setDate(2, Date.valueOf(workDate));
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next() ? Optional.of(mapWorkEntry(resultSet)) : Optional.empty();
            }
        } catch (SQLException exception) {
            throw new IllegalStateException("Unable to find active work entry for " + workDate + ".", exception);
        }
    }

    @Override
    public List<WorkEntry> findBetween(LocalDate startDate, LocalDate endDate) {
        return findActiveBetween(startDate, endDate);
    }

    @Override
    public List<WorkEntry> findActiveBetween(LocalDate startDate, LocalDate endDate) {
        Objects.requireNonNull(startDate, "startDate cannot be null");
        Objects.requireNonNull(endDate, "endDate cannot be null");

        try (Connection connection = databaseManager.openConnection();
             PreparedStatement statement = connection.prepareStatement("""
                     SELECT id, work_date, day_type, duration_minutes, tags, notes, raw_imported_value
                     FROM work_entries we
                     WHERE profile_id = ?
                       AND work_date BETWEEN ? AND ?
                       AND active = TRUE
                       AND entry_version = (
                           SELECT MAX(inner_we.entry_version)
                           FROM work_entries inner_we
                           WHERE inner_we.profile_id = we.profile_id
                             AND inner_we.work_date = we.work_date
                             AND inner_we.active = TRUE
                       )
                     ORDER BY work_date ASC
                     """)) {
            statement.setString(1, currentProfileId(connection));
            statement.setDate(2, Date.valueOf(startDate));
            statement.setDate(3, Date.valueOf(endDate));
            try (ResultSet resultSet = statement.executeQuery()) {
                List<WorkEntry> entries = new java.util.ArrayList<>();
                while (resultSet.next()) {
                    entries.add(mapWorkEntry(resultSet));
                }
                entries.sort(Comparator.comparing(WorkEntry::workDate));
                return List.copyOf(entries);
            }
        } catch (SQLException exception) {
            throw new IllegalStateException("Unable to load work entries between " + startDate + " and " + endDate + ".", exception);
        }
    }

    @Override
    public void save(WorkEntry workEntry) {
        Objects.requireNonNull(workEntry, "workEntry cannot be null");

        try (Connection connection = databaseManager.openConnection()) {
            boolean previousAutoCommit = connection.getAutoCommit();
            connection.setAutoCommit(false);
            try {
                String profileId = currentProfileId(connection);
                if (exists(connection, workEntry.id(), profileId)) {
                    updateExisting(connection, workEntry, profileId);
                } else {
                    insertNew(connection, workEntry, nextEntryVersion(connection, profileId, workEntry.workDate()), profileId);
                }
                writeAuditLog(connection, workEntry, profileId);
                connection.commit();
            } catch (Exception exception) {
                connection.rollback();
                throw exception;
            } finally {
                connection.setAutoCommit(previousAutoCommit);
            }
        } catch (SQLException exception) {
            throw new IllegalStateException("Unable to save work entry for " + workEntry.workDate() + ".", exception);
        }
    }

    private boolean exists(Connection connection, UUID id, String profileId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("SELECT COUNT(*) FROM work_entries WHERE id = ? AND profile_id = ?")) {
            statement.setString(1, id.toString());
            statement.setString(2, profileId);
            try (ResultSet resultSet = statement.executeQuery()) {
                resultSet.next();
                return resultSet.getInt(1) > 0;
            }
        }
    }

    private void updateExisting(Connection connection, WorkEntry workEntry, String profileId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                UPDATE work_entries
                SET work_date = ?,
                    day_type = ?,
                    duration_minutes = ?,
                    tags = ?,
                    notes = ?,
                    raw_imported_value = ?,
                    active = TRUE,
                    updated_at = CURRENT_TIMESTAMP
                WHERE id = ? AND profile_id = ?
                """)) {
            statement.setDate(1, Date.valueOf(workEntry.workDate()));
            statement.setString(2, workEntry.dayType().name());
            statement.setInt(3, workEntry.duration().totalMinutes());
            statement.setString(4, serializeTags(workEntry.tags()));
            statement.setString(5, workEntry.notes());
            statement.setString(6, workEntry.rawImportedValue());
            statement.setString(7, workEntry.id().toString());
            statement.setString(8, profileId);
            statement.executeUpdate();
        }
    }

    private void insertNew(Connection connection, WorkEntry workEntry, int entryVersion, String profileId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                INSERT INTO work_entries (
                    id,
                    profile_id,
                    work_date,
                    day_type,
                    duration_minutes,
                    tags,
                    notes,
                    raw_imported_value,
                    entry_version,
                    import_conflict_strategy,
                    active
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """)) {
            statement.setString(1, workEntry.id().toString());
            statement.setString(2, profileId);
            statement.setDate(3, Date.valueOf(workEntry.workDate()));
            statement.setString(4, workEntry.dayType().name());
            statement.setInt(5, workEntry.duration().totalMinutes());
            statement.setString(6, serializeTags(workEntry.tags()));
            statement.setString(7, workEntry.notes());
            statement.setString(8, workEntry.rawImportedValue());
            statement.setInt(9, Math.max(1, entryVersion));
            statement.setString(10, "MANUAL_WEEKLY_EDIT");
            statement.setBoolean(11, true);
            statement.executeUpdate();
        }
    }

    private int nextEntryVersion(Connection connection, String profileId, LocalDate workDate) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                SELECT COALESCE(MAX(entry_version), 0) + 1
                FROM work_entries
                WHERE profile_id = ? AND work_date = ?
                """)) {
            statement.setString(1, profileId);
            statement.setDate(2, Date.valueOf(workDate));
            try (ResultSet resultSet = statement.executeQuery()) {
                resultSet.next();
                return Math.max(1, resultSet.getInt(1));
            }
        }
    }

    private void writeAuditLog(Connection connection, WorkEntry workEntry, String profileId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                INSERT INTO audit_logs (id, event_type, event_summary, entity_type, entity_id)
                VALUES (?, ?, ?, ?, ?)
                """)) {
            statement.setString(1, UUID.randomUUID().toString());
            statement.setString(2, "WORK_ENTRY_SAVED");
            statement.setString(3, "Weekly editor saved " + workEntry.duration() + " for " + workEntry.workDate() + " under profile " + profileId + ".");
            statement.setString(4, "work_entries");
            statement.setString(5, workEntry.id().toString());
            statement.executeUpdate();
        }
    }

    private String currentProfileId(Connection connection) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("SELECT current_profile_id FROM settings WHERE id = 'default' LIMIT 1")) {
            try (ResultSet resultSet = statement.executeQuery()) {
                if (resultSet.next()) {
                    String value = resultSet.getString(1);
                    if (value != null && !value.isBlank()) {
                        return value;
                    }
                }
            }
        }
        return UserSettings.DEFAULT_PROFILE_ID.toString();
    }

    private WorkEntry mapWorkEntry(ResultSet resultSet) throws SQLException {
        return new WorkEntry(
                UUID.fromString(resultSet.getString("id")),
                resultSet.getDate("work_date").toLocalDate(),
                DayType.valueOf(resultSet.getString("day_type")),
                WorkDuration.ofMinutes(resultSet.getInt("duration_minutes")),
                parseTags(resultSet.getString("tags")),
                resultSet.getString("notes"),
                resultSet.getString("raw_imported_value")
        );
    }

    private Set<String> parseTags(String rawTags) {
        if (rawTags == null || rawTags.isBlank()) {
            return Set.of();
        }
        return Arrays.stream(rawTags.split(","))
                .map(String::trim)
                .filter(value -> !value.isBlank())
                .collect(java.util.stream.Collectors.toCollection(LinkedHashSet::new));
    }

    private String serializeTags(Set<String> tags) {
        if (tags == null || tags.isEmpty()) {
            return "";
        }
        return tags.stream()
                .map(String::trim)
                .filter(value -> !value.isBlank())
                .collect(java.util.stream.Collectors.joining(", "));
    }
}
