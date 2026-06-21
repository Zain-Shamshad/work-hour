package com.workhour.infrastructure.repository;

import com.workhour.application.repository.WorkTagRepository;
import com.workhour.domain.configuration.WorkTag;
import com.workhour.domain.model.DayType;
import com.workhour.infrastructure.database.DatabaseManager;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

public final class JdbcWorkTagRepository implements WorkTagRepository {
    private final DatabaseManager databaseManager;

    public JdbcWorkTagRepository(DatabaseManager databaseManager) {
        this.databaseManager = Objects.requireNonNull(databaseManager, "databaseManager cannot be null");
        this.databaseManager.initializeSchema();
    }

    @Override
    public List<WorkTag> findAllActive() {
        try (Connection connection = databaseManager.openConnection();
             PreparedStatement statement = connection.prepareStatement("""
                     SELECT id, name, default_day_type, paid_by_default, pay_multiplier, color_hex, notes, active
                     FROM work_tags
                     WHERE active = TRUE
                     ORDER BY name ASC
                     """)) {
            List<WorkTag> tags = new ArrayList<>();
            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    tags.add(map(resultSet));
                }
            }
            return List.copyOf(tags);
        } catch (SQLException exception) {
            throw new IllegalStateException("Unable to load work tags.", exception);
        }
    }

    @Override
    public Optional<WorkTag> findActiveByName(String name) {
        if (name == null || name.trim().isBlank()) {
            return Optional.empty();
        }
        try (Connection connection = databaseManager.openConnection();
             PreparedStatement statement = connection.prepareStatement("""
                     SELECT id, name, default_day_type, paid_by_default, pay_multiplier, color_hex, notes, active
                     FROM work_tags
                     WHERE LOWER(name) = LOWER(?) AND active = TRUE
                     LIMIT 1
                     """)) {
            statement.setString(1, name.trim());
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next() ? Optional.of(map(resultSet)) : Optional.empty();
            }
        } catch (SQLException exception) {
            throw new IllegalStateException("Unable to find work tag by name: " + name, exception);
        }
    }

    @Override
    public void save(WorkTag tag) {
        Objects.requireNonNull(tag, "tag cannot be null");
        try (Connection connection = databaseManager.openConnection()) {
            boolean previousAutoCommit = connection.getAutoCommit();
            connection.setAutoCommit(false);
            try {
                boolean exists = exists(connection, tag.id());
                if (exists) {
                    update(connection, tag);
                } else {
                    deactivateDuplicateName(connection, tag.name(), tag.id());
                    insert(connection, tag);
                }
                writeAuditLog(connection, "WORK_TAG_SAVED", "Saved tag " + tag.name() + ".", tag.id());
                connection.commit();
            } catch (Exception exception) {
                connection.rollback();
                throw exception;
            } finally {
                connection.setAutoCommit(previousAutoCommit);
            }
        } catch (SQLException exception) {
            throw new IllegalStateException("Unable to save work tag " + tag.name() + ".", exception);
        }
    }

    @Override
    public void deactivate(UUID id) {
        Objects.requireNonNull(id, "id cannot be null");
        try (Connection connection = databaseManager.openConnection()) {
            boolean previousAutoCommit = connection.getAutoCommit();
            connection.setAutoCommit(false);
            try (PreparedStatement statement = connection.prepareStatement("""
                    UPDATE work_tags SET active = FALSE, updated_at = CURRENT_TIMESTAMP WHERE id = ?
                    """)) {
                statement.setString(1, id.toString());
                statement.executeUpdate();
                writeAuditLog(connection, "WORK_TAG_DEACTIVATED", "Deactivated work tag.", id);
                connection.commit();
            } catch (Exception exception) {
                connection.rollback();
                throw exception;
            } finally {
                connection.setAutoCommit(previousAutoCommit);
            }
        } catch (SQLException exception) {
            throw new IllegalStateException("Unable to deactivate work tag " + id + ".", exception);
        }
    }

    private boolean exists(Connection connection, UUID id) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("SELECT COUNT(*) FROM work_tags WHERE id = ?")) {
            statement.setString(1, id.toString());
            try (ResultSet resultSet = statement.executeQuery()) {
                resultSet.next();
                return resultSet.getInt(1) > 0;
            }
        }
    }

    private void deactivateDuplicateName(Connection connection, String name, UUID currentId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                UPDATE work_tags
                SET active = FALSE, updated_at = CURRENT_TIMESTAMP
                WHERE LOWER(name) = LOWER(?) AND id <> ?
                """)) {
            statement.setString(1, name);
            statement.setString(2, currentId.toString());
            statement.executeUpdate();
        }
    }

    private void insert(Connection connection, WorkTag tag) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                INSERT INTO work_tags (id, name, default_day_type, paid_by_default, pay_multiplier, color_hex, notes, active)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                """)) {
            fill(statement, tag);
            statement.executeUpdate();
        }
    }

    private void update(Connection connection, WorkTag tag) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                UPDATE work_tags
                SET name = ?, default_day_type = ?, paid_by_default = ?, pay_multiplier = ?, color_hex = ?, notes = ?, active = ?, updated_at = CURRENT_TIMESTAMP
                WHERE id = ?
                """)) {
            statement.setString(1, tag.name());
            statement.setString(2, tag.defaultDayType().name());
            statement.setBoolean(3, tag.paidByDefault());
            statement.setBigDecimal(4, tag.payMultiplier());
            statement.setString(5, tag.colorHex());
            statement.setString(6, tag.notes());
            statement.setBoolean(7, tag.active());
            statement.setString(8, tag.id().toString());
            statement.executeUpdate();
        }
    }

    private void fill(PreparedStatement statement, WorkTag tag) throws SQLException {
        statement.setString(1, tag.id().toString());
        statement.setString(2, tag.name());
        statement.setString(3, tag.defaultDayType().name());
        statement.setBoolean(4, tag.paidByDefault());
        statement.setBigDecimal(5, tag.payMultiplier());
        statement.setString(6, tag.colorHex());
        statement.setString(7, tag.notes());
        statement.setBoolean(8, tag.active());
    }

    private WorkTag map(ResultSet resultSet) throws SQLException {
        BigDecimal multiplier = resultSet.getBigDecimal("pay_multiplier");
        return new WorkTag(
                UUID.fromString(resultSet.getString("id")),
                resultSet.getString("name"),
                DayType.valueOf(resultSet.getString("default_day_type")),
                resultSet.getBoolean("paid_by_default"),
                multiplier,
                resultSet.getString("color_hex"),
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
            statement.setString(4, "work_tags");
            statement.setString(5, id.toString());
            statement.executeUpdate();
        }
    }
}
