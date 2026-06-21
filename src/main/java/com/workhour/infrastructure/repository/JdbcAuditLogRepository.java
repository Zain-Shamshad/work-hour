package com.workhour.infrastructure.repository;

import com.workhour.application.repository.AuditLogRepository;
import com.workhour.domain.audit.AuditLogEntry;
import com.workhour.domain.audit.AuditLogFilter;
import com.workhour.infrastructure.database.DatabaseManager;

import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

public final class JdbcAuditLogRepository implements AuditLogRepository {
    private final DatabaseManager databaseManager;

    public JdbcAuditLogRepository(DatabaseManager databaseManager) {
        this.databaseManager = Objects.requireNonNull(databaseManager, "databaseManager cannot be null");
        this.databaseManager.initializeSchema();
    }

    @Override
    public List<AuditLogEntry> find(AuditLogFilter filter) {
        AuditLogFilter safeFilter = filter == null ? AuditLogFilter.recent() : filter;
        StringBuilder sql = new StringBuilder("""
                SELECT id, event_type, event_summary, entity_type, entity_id, created_at
                FROM audit_logs
                WHERE 1 = 1
                """);
        List<SqlBinder> binders = new ArrayList<>();

        if (!safeFilter.searchText().isBlank()) {
            sql.append(" AND (LOWER(event_type) LIKE ? OR LOWER(event_summary) LIKE ? OR LOWER(COALESCE(entity_type, '')) LIKE ? OR LOWER(COALESCE(entity_id, '')) LIKE ?) ");
            String like = "%" + safeFilter.searchText().toLowerCase() + "%";
            binders.add(statement -> statement.setString(nextIndex(statement), like));
            binders.add(statement -> statement.setString(nextIndex(statement), like));
            binders.add(statement -> statement.setString(nextIndex(statement), like));
            binders.add(statement -> statement.setString(nextIndex(statement), like));
        }
        if (!safeFilter.eventType().isBlank()) {
            sql.append(" AND event_type = ? ");
            binders.add(statement -> statement.setString(nextIndex(statement), safeFilter.eventType()));
        }
        if (safeFilter.fromDate() != null) {
            sql.append(" AND CAST(created_at AS DATE) >= ? ");
            binders.add(statement -> statement.setDate(nextIndex(statement), Date.valueOf(safeFilter.fromDate())));
        }
        if (safeFilter.toDate() != null) {
            sql.append(" AND CAST(created_at AS DATE) <= ? ");
            binders.add(statement -> statement.setDate(nextIndex(statement), Date.valueOf(safeFilter.toDate())));
        }
        sql.append(" ORDER BY created_at DESC LIMIT ? ");

        try (Connection connection = databaseManager.openConnection();
             PreparedStatement statement = connection.prepareStatement(sql.toString())) {
            ParameterIndex.reset();
            for (SqlBinder binder : binders) {
                binder.bind(statement);
            }
            statement.setInt(nextIndex(statement), safeFilter.limit());
            try (ResultSet resultSet = statement.executeQuery()) {
                List<AuditLogEntry> entries = new ArrayList<>();
                while (resultSet.next()) {
                    entries.add(map(resultSet));
                }
                return List.copyOf(entries);
            }
        } catch (SQLException exception) {
            throw new IllegalStateException("Unable to load audit logs.", exception);
        }
    }

    @Override
    public List<String> findEventTypes() {
        try (Connection connection = databaseManager.openConnection();
             PreparedStatement statement = connection.prepareStatement("""
                     SELECT DISTINCT event_type
                     FROM audit_logs
                     ORDER BY event_type ASC
                     """)) {
            try (ResultSet resultSet = statement.executeQuery()) {
                List<String> types = new ArrayList<>();
                while (resultSet.next()) {
                    types.add(resultSet.getString("event_type"));
                }
                return List.copyOf(types);
            }
        } catch (SQLException exception) {
            throw new IllegalStateException("Unable to load audit event types.", exception);
        }
    }

    private AuditLogEntry map(ResultSet resultSet) throws SQLException {
        String entityIdText = resultSet.getString("entity_id");
        UUID entityId = null;
        if (entityIdText != null && !entityIdText.isBlank()) {
            try {
                entityId = UUID.fromString(entityIdText);
            } catch (IllegalArgumentException ignored) {
                entityId = null;
            }
        }
        Timestamp createdAt = resultSet.getTimestamp("created_at");
        return new AuditLogEntry(
                UUID.fromString(resultSet.getString("id")),
                resultSet.getString("event_type"),
                resultSet.getString("event_summary"),
                resultSet.getString("entity_type"),
                entityId,
                createdAt.toLocalDateTime()
        );
    }

    @FunctionalInterface
    private interface SqlBinder {
        void bind(PreparedStatement statement) throws SQLException;
    }

    private static int nextIndex(PreparedStatement ignored) {
        return ParameterIndex.next();
    }

    private static final class ParameterIndex {
        private static final ThreadLocal<Integer> INDEX = ThreadLocal.withInitial(() -> 1);
        private static int next() {
            int value = INDEX.get();
            INDEX.set(value + 1);
            return value;
        }
        private static void reset() {
            INDEX.set(1);
        }
    }
}
