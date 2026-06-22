package com.workhour.infrastructure.repository;

import com.workhour.application.repository.RecordAttachmentRepository;
import com.workhour.domain.attachment.RecordAttachment;
import com.workhour.domain.settings.UserSettings;
import com.workhour.infrastructure.database.DatabaseManager;

import java.nio.file.Path;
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

public final class JdbcRecordAttachmentRepository implements RecordAttachmentRepository {
    private final DatabaseManager databaseManager;
    public JdbcRecordAttachmentRepository(DatabaseManager databaseManager) {
        this.databaseManager = Objects.requireNonNull(databaseManager, "databaseManager cannot be null");
        this.databaseManager.initializeSchema();
    }

    @Override
    public RecordAttachment save(RecordAttachment attachment) {
        Objects.requireNonNull(attachment, "attachment cannot be null");
        try (Connection connection = databaseManager.openConnection()) {
            boolean oldAutoCommit = connection.getAutoCommit();
            connection.setAutoCommit(false);
            try {
                UUID profileId = currentProfileId(connection);
                try (PreparedStatement statement = connection.prepareStatement("""
                        MERGE INTO record_attachments (
                            id, profile_id, period_type, period_start, period_end, document_type, file_path, description, created_at
                        ) KEY(id)
                        VALUES (?, ?, ?, ?, ?, ?, ?, ?, CURRENT_TIMESTAMP)
                        """)) {
                    statement.setString(1, attachment.id().toString());
                    statement.setString(2, profileId.toString());
                    statement.setString(3, attachment.periodType());
                    statement.setDate(4, Date.valueOf(attachment.periodStart()));
                    statement.setDate(5, Date.valueOf(attachment.periodEnd()));
                    statement.setString(6, attachment.documentType());
                    statement.setString(7, attachment.filePath().toString());
                    statement.setString(8, attachment.description());
                    statement.executeUpdate();
                }
                audit(connection, attachment, profileId);
                connection.commit();
                return new RecordAttachment(attachment.id(), profileId, attachment.periodType(), attachment.periodStart(), attachment.periodEnd(), attachment.documentType(), attachment.filePath(), attachment.description(), attachment.createdAt());
            } catch (Exception exception) {
                connection.rollback();
                throw exception;
            } finally {
                connection.setAutoCommit(oldAutoCommit);
            }
        } catch (SQLException exception) {
            throw new IllegalStateException("Unable to save attachment.", exception);
        }
    }

    @Override
    public List<RecordAttachment> recentForCurrentProfile(int limit) {
        try (Connection connection = databaseManager.openConnection();
             PreparedStatement statement = connection.prepareStatement("""
                     SELECT * FROM record_attachments
                     WHERE profile_id = ?
                     ORDER BY created_at DESC
                     LIMIT ?
                     """)) {
            statement.setString(1, currentProfileId(connection).toString());
            statement.setInt(2, Math.max(1, limit));
            try (ResultSet rs = statement.executeQuery()) {
                List<RecordAttachment> results = new ArrayList<>();
                while (rs.next()) {
                    results.add(map(rs));
                }
                return List.copyOf(results);
            }
        } catch (SQLException exception) {
            throw new IllegalStateException("Unable to load attachments.", exception);
        }
    }

    private RecordAttachment map(ResultSet rs) throws SQLException {
        return new RecordAttachment(
                UUID.fromString(rs.getString("id")),
                UUID.fromString(rs.getString("profile_id")),
                rs.getString("period_type"),
                rs.getDate("period_start").toLocalDate(),
                rs.getDate("period_end").toLocalDate(),
                rs.getString("document_type"),
                Path.of(rs.getString("file_path")),
                rs.getString("description"),
                rs.getTimestamp("created_at").toLocalDateTime()
        );
    }

    private UUID currentProfileId(Connection connection) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("SELECT current_profile_id FROM settings WHERE id = 'default' LIMIT 1")) {
            try (ResultSet resultSet = statement.executeQuery()) {
                if (resultSet.next()) {
                    String value = resultSet.getString(1);
                    if (value != null && !value.isBlank()) return UUID.fromString(value);
                }
            }
        }
        return UserSettings.DEFAULT_PROFILE_ID;
    }

    private void audit(Connection connection, RecordAttachment attachment, UUID profileId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                INSERT INTO audit_logs (id, event_type, event_summary, entity_type, entity_id)
                VALUES (?, ?, ?, ?, ?)
                """)) {
            statement.setString(1, UUID.randomUUID().toString());
            statement.setString(2, "ATTACHMENT_SAVED");
            statement.setString(3, "Attached " + attachment.documentType() + " to " + attachment.periodType() + " " + attachment.periodStart() + " - " + attachment.periodEnd() + " for profile " + profileId + ".");
            statement.setString(4, "record_attachments");
            statement.setString(5, attachment.id().toString());
            statement.executeUpdate();
        }
    }
}
