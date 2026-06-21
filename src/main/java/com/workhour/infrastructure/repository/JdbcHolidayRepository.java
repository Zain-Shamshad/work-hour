package com.workhour.infrastructure.repository;

import com.workhour.application.repository.HolidayRepository;
import com.workhour.domain.configuration.Holiday;
import com.workhour.domain.model.DayType;
import com.workhour.domain.value.WorkDuration;
import com.workhour.infrastructure.database.DatabaseManager;

import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

public final class JdbcHolidayRepository implements HolidayRepository {
    private final DatabaseManager databaseManager;

    public JdbcHolidayRepository(DatabaseManager databaseManager) {
        this.databaseManager = Objects.requireNonNull(databaseManager, "databaseManager cannot be null");
        this.databaseManager.initializeSchema();
    }

    @Override
    public List<Holiday> findBetween(java.time.LocalDate startDate, java.time.LocalDate endDate) {
        Objects.requireNonNull(startDate, "startDate cannot be null");
        Objects.requireNonNull(endDate, "endDate cannot be null");
        try (Connection connection = databaseManager.openConnection();
             PreparedStatement statement = connection.prepareStatement("""
                     SELECT id, holiday_date, name, day_type, paid_minutes, tags, notes, active
                     FROM holidays
                     WHERE holiday_date BETWEEN ? AND ? AND active = TRUE
                     ORDER BY holiday_date ASC, name ASC
                     """)) {
            statement.setDate(1, Date.valueOf(startDate));
            statement.setDate(2, Date.valueOf(endDate));
            return readList(statement);
        } catch (SQLException exception) {
            throw new IllegalStateException("Unable to load holidays between " + startDate + " and " + endDate + ".", exception);
        }
    }

    @Override
    public List<Holiday> findAllActive() {
        try (Connection connection = databaseManager.openConnection();
             PreparedStatement statement = connection.prepareStatement("""
                     SELECT id, holiday_date, name, day_type, paid_minutes, tags, notes, active
                     FROM holidays
                     WHERE active = TRUE
                     ORDER BY holiday_date DESC, name ASC
                     """)) {
            return readList(statement);
        } catch (SQLException exception) {
            throw new IllegalStateException("Unable to load holidays.", exception);
        }
    }

    @Override
    public Optional<Holiday> findByDate(java.time.LocalDate date) {
        Objects.requireNonNull(date, "date cannot be null");
        try (Connection connection = databaseManager.openConnection();
             PreparedStatement statement = connection.prepareStatement("""
                     SELECT id, holiday_date, name, day_type, paid_minutes, tags, notes, active
                     FROM holidays
                     WHERE holiday_date = ? AND active = TRUE
                     ORDER BY updated_at DESC, created_at DESC
                     LIMIT 1
                     """)) {
            statement.setDate(1, Date.valueOf(date));
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next() ? Optional.of(map(resultSet)) : Optional.empty();
            }
        } catch (SQLException exception) {
            throw new IllegalStateException("Unable to find holiday for " + date + ".", exception);
        }
    }

    @Override
    public void save(Holiday holiday) {
        Objects.requireNonNull(holiday, "holiday cannot be null");
        try (Connection connection = databaseManager.openConnection()) {
            boolean previousAutoCommit = connection.getAutoCommit();
            connection.setAutoCommit(false);
            try {
                if (exists(connection, holiday.id())) {
                    update(connection, holiday);
                } else {
                    insert(connection, holiday);
                }
                writeAuditLog(connection, "HOLIDAY_SAVED", "Saved holiday " + holiday.name() + " for " + holiday.holidayDate() + ".", holiday.id());
                connection.commit();
            } catch (Exception exception) {
                connection.rollback();
                throw exception;
            } finally {
                connection.setAutoCommit(previousAutoCommit);
            }
        } catch (SQLException exception) {
            throw new IllegalStateException("Unable to save holiday " + holiday.name() + ".", exception);
        }
    }

    @Override
    public void deactivate(UUID id) {
        Objects.requireNonNull(id, "id cannot be null");
        try (Connection connection = databaseManager.openConnection()) {
            boolean previousAutoCommit = connection.getAutoCommit();
            connection.setAutoCommit(false);
            try (PreparedStatement statement = connection.prepareStatement("""
                    UPDATE holidays SET active = FALSE, updated_at = CURRENT_TIMESTAMP WHERE id = ?
                    """)) {
                statement.setString(1, id.toString());
                statement.executeUpdate();
                writeAuditLog(connection, "HOLIDAY_DEACTIVATED", "Deactivated holiday.", id);
                connection.commit();
            } catch (Exception exception) {
                connection.rollback();
                throw exception;
            } finally {
                connection.setAutoCommit(previousAutoCommit);
            }
        } catch (SQLException exception) {
            throw new IllegalStateException("Unable to deactivate holiday " + id + ".", exception);
        }
    }

    private List<Holiday> readList(PreparedStatement statement) throws SQLException {
        List<Holiday> holidays = new ArrayList<>();
        try (ResultSet resultSet = statement.executeQuery()) {
            while (resultSet.next()) {
                holidays.add(map(resultSet));
            }
        }
        return List.copyOf(holidays);
    }

    private boolean exists(Connection connection, UUID id) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("SELECT COUNT(*) FROM holidays WHERE id = ?")) {
            statement.setString(1, id.toString());
            try (ResultSet resultSet = statement.executeQuery()) {
                resultSet.next();
                return resultSet.getInt(1) > 0;
            }
        }
    }

    private void insert(Connection connection, Holiday holiday) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                INSERT INTO holidays (id, holiday_date, name, day_type, paid_minutes, tags, notes, active)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                """)) {
            fill(statement, holiday);
            statement.executeUpdate();
        }
    }

    private void update(Connection connection, Holiday holiday) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                UPDATE holidays
                SET holiday_date = ?, name = ?, day_type = ?, paid_minutes = ?, tags = ?, notes = ?, active = ?, updated_at = CURRENT_TIMESTAMP
                WHERE id = ?
                """)) {
            statement.setDate(1, Date.valueOf(holiday.holidayDate()));
            statement.setString(2, holiday.name());
            statement.setString(3, holiday.dayType().name());
            statement.setInt(4, holiday.paidDuration().totalMinutes());
            statement.setString(5, holiday.serializedTags());
            statement.setString(6, holiday.notes());
            statement.setBoolean(7, holiday.active());
            statement.setString(8, holiday.id().toString());
            statement.executeUpdate();
        }
    }

    private void fill(PreparedStatement statement, Holiday holiday) throws SQLException {
        statement.setString(1, holiday.id().toString());
        statement.setDate(2, Date.valueOf(holiday.holidayDate()));
        statement.setString(3, holiday.name());
        statement.setString(4, holiday.dayType().name());
        statement.setInt(5, holiday.paidDuration().totalMinutes());
        statement.setString(6, holiday.serializedTags());
        statement.setString(7, holiday.notes());
        statement.setBoolean(8, holiday.active());
    }

    private Holiday map(ResultSet resultSet) throws SQLException {
        return new Holiday(
                UUID.fromString(resultSet.getString("id")),
                resultSet.getDate("holiday_date").toLocalDate(),
                resultSet.getString("name"),
                DayType.valueOf(resultSet.getString("day_type")),
                WorkDuration.ofMinutes(resultSet.getInt("paid_minutes")),
                Holiday.parseTags(resultSet.getString("tags")),
                resultSet.getString("notes"),
                resultSet.getBoolean("active")
        );
    }

    private void writeAuditLog(Connection connection, String eventType, String summary, UUID id) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                INSERT INTO audit_logs (id, event_type, event_summary, entity_type, entity_id)
                VALUES (?, ?, ?, ?, ?)
                """)) {
            statement.setString(1, UUID.randomUUID().toString());
            statement.setString(2, eventType);
            statement.setString(3, summary);
            statement.setString(4, "holidays");
            statement.setString(5, id.toString());
            statement.executeUpdate();
        }
    }
}
