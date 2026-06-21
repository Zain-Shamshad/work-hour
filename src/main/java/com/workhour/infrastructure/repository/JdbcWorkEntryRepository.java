package com.workhour.infrastructure.repository;

import com.workhour.application.repository.WorkEntryRepository;
import com.workhour.domain.model.DayType;
import com.workhour.domain.model.WorkEntry;
import com.workhour.domain.value.WorkDuration;
import com.workhour.infrastructure.database.DatabaseManager;

import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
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
                     WHERE id = ?
                     LIMIT 1
                     """)) {
            statement.setString(1, id.toString());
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
                     WHERE work_date = ? AND active = TRUE
                     ORDER BY entry_version DESC, updated_at DESC, created_at DESC
                     LIMIT 1
                     """)) {
            statement.setDate(1, Date.valueOf(workDate));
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
                     WHERE work_date BETWEEN ? AND ?
                       AND active = TRUE
                       AND entry_version = (
                           SELECT MAX(inner_we.entry_version)
                           FROM work_entries inner_we
                           WHERE inner_we.work_date = we.work_date
                             AND inner_we.active = TRUE
                       )
                     ORDER BY work_date ASC
                     """)) {
            statement.setDate(1, Date.valueOf(startDate));
            statement.setDate(2, Date.valueOf(endDate));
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
                if (exists(connection, workEntry.id())) {
                    updateExisting(connection, workEntry);
                } else {
                    insertNew(connection, workEntry, nextEntryVersion(connection, workEntry.workDate()));
                }
                writeAuditLog(connection, workEntry);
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

    private boolean exists(Connection connection, UUID id) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("SELECT COUNT(*) FROM work_entries WHERE id = ?")) {
            statement.setString(1, id.toString());
            try (ResultSet resultSet = statement.executeQuery()) {
                resultSet.next();
                return resultSet.getInt(1) > 0;
            }
        }
    }

    private void updateExisting(Connection connection, WorkEntry workEntry) throws SQLException {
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
                WHERE id = ?
                """)) {
            statement.setDate(1, Date.valueOf(workEntry.workDate()));
            statement.setString(2, workEntry.dayType().name());
            statement.setInt(3, workEntry.duration().totalMinutes());
            statement.setString(4, serializeTags(workEntry.tags()));
            statement.setString(5, workEntry.notes());
            statement.setString(6, workEntry.rawImportedValue());
            statement.setString(7, workEntry.id().toString());
            statement.executeUpdate();
        }
    }

    private void insertNew(Connection connection, WorkEntry workEntry, int entryVersion) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                INSERT INTO work_entries (
                    id,
                    work_date,
                    day_type,
                    duration_minutes,
                    tags,
                    notes,
                    raw_imported_value,
                    entry_version,
                    import_conflict_strategy,
                    active
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """)) {
            statement.setString(1, workEntry.id().toString());
            statement.setDate(2, Date.valueOf(workEntry.workDate()));
            statement.setString(3, workEntry.dayType().name());
            statement.setInt(4, workEntry.duration().totalMinutes());
            statement.setString(5, serializeTags(workEntry.tags()));
            statement.setString(6, workEntry.notes());
            statement.setString(7, workEntry.rawImportedValue());
            statement.setInt(8, Math.max(1, entryVersion));
            statement.setString(9, "MANUAL_WEEKLY_EDIT");
            statement.setBoolean(10, true);
            statement.executeUpdate();
        }
    }

    private int nextEntryVersion(Connection connection, LocalDate workDate) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                SELECT COALESCE(MAX(entry_version), 0) + 1
                FROM work_entries
                WHERE work_date = ?
                """)) {
            statement.setDate(1, Date.valueOf(workDate));
            try (ResultSet resultSet = statement.executeQuery()) {
                resultSet.next();
                return Math.max(1, resultSet.getInt(1));
            }
        }
    }

    private void writeAuditLog(Connection connection, WorkEntry workEntry) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                INSERT INTO audit_logs (id, event_type, event_summary, entity_type, entity_id)
                VALUES (?, ?, ?, ?, ?)
                """)) {
            statement.setString(1, UUID.randomUUID().toString());
            statement.setString(2, "WORK_ENTRY_SAVED");
            statement.setString(3, "Weekly editor saved " + workEntry.duration() + " for " + workEntry.workDate() + ".");
            statement.setString(4, "work_entries");
            statement.setString(5, workEntry.id().toString());
            statement.executeUpdate();
        }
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
