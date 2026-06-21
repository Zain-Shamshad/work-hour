package com.workhour.infrastructure.repository;

import com.workhour.application.repository.ImportDraftRepository;
import com.workhour.domain.importing.FolderImportPreview;
import com.workhour.domain.importing.ImportBatchStatus;
import com.workhour.domain.importing.ImportDraftDecision;
import com.workhour.domain.importing.ImportDraftFileResult;
import com.workhour.domain.importing.ImportDraftSaveResult;
import com.workhour.domain.importing.ImportedWorkEntry;
import com.workhour.domain.importing.ParsedTimesheetFile;
import com.workhour.domain.validation.ValidationIssue;
import com.workhour.infrastructure.database.DatabaseManager;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

public final class JdbcImportDraftRepository implements ImportDraftRepository {

    private final DatabaseManager databaseManager;

    public JdbcImportDraftRepository(DatabaseManager databaseManager) {
        this.databaseManager = Objects.requireNonNull(databaseManager, "databaseManager cannot be null");
        this.databaseManager.initializeSchema();
    }

    @Override
    public ImportDraftSaveResult savePreviewAsDraft(FolderImportPreview preview) {
        Objects.requireNonNull(preview, "preview cannot be null");

        UUID batchId = UUID.randomUUID();
        List<ImportDraftFileResult> fileResults = new ArrayList<>();
        ImportBatchStatus batchStatus = determineBatchStatus(preview);

        try (Connection connection = databaseManager.openConnection()) {
            boolean oldAutoCommit = connection.getAutoCommit();
            connection.setAutoCommit(false);

            try {
                insertImportBatch(connection, batchId, preview, batchStatus);
                for (ValidationIssue folderIssue : preview.folderIssues()) {
                    insertValidationIssue(connection, batchId, null, folderIssue);
                }

                for (ParsedTimesheetFile file : preview.parsedFiles()) {
                    fileResults.add(saveParsedFile(connection, batchId, file));
                }

                insertAuditLog(
                        connection,
                        "IMPORT_DRAFT_CREATED",
                        "Import draft created from " + preview.rootFolder() + " with " + fileResults.size() + " file(s).",
                        "import_batch",
                        batchId
                );

                connection.commit();
                connection.setAutoCommit(oldAutoCommit);
            } catch (Exception exception) {
                connection.rollback();
                connection.setAutoCommit(oldAutoCommit);
                throw exception;
            }
        } catch (SQLException exception) {
            throw new IllegalStateException("Unable to save import draft. No partial import was committed.", exception);
        }

        return new ImportDraftSaveResult(batchId, batchStatus, fileResults);
    }

    private ImportBatchStatus determineBatchStatus(FolderImportPreview preview) {
        boolean folderHasErrors = preview.folderIssues().stream().anyMatch(issue -> issue.severity().name().equals("ERROR"));
        boolean anyNeedsReview = preview.parsedFiles().stream().anyMatch(file -> !file.isSaveSafeWithoutReview());
        return folderHasErrors || anyNeedsReview ? ImportBatchStatus.REVIEW_REQUIRED : ImportBatchStatus.DRAFT;
    }

    private ImportDraftFileResult saveParsedFile(Connection connection, UUID batchId, ParsedTimesheetFile file) throws SQLException {
        String sourcePath = normalizedPath(file.sourcePath());
        String sourcePathKey = sha256(sourcePath);
        String fileHash = sha256(file.rawText());

        if (alreadyImported(connection, sourcePathKey, fileHash)) {
            return new ImportDraftFileResult(
                    file.sourcePath(),
                    file.status(),
                    ImportDraftDecision.SKIPPED_DUPLICATE,
                    0,
                    "This exact source file was already staged before, so it was skipped."
            );
        }

        ImportDraftDecision decision = file.isSaveSafeWithoutReview()
                ? ImportDraftDecision.SAVED_TO_DRAFT
                : ImportDraftDecision.BLOCKED_NEEDS_REVIEW;
        UUID importedFileId = UUID.randomUUID();

        insertImportedFile(connection, batchId, importedFileId, file, sourcePath, sourcePathKey, fileHash, decision);

        for (ValidationIssue issue : file.issues()) {
            insertValidationIssue(connection, batchId, importedFileId, issue);
        }

        String entrySaveStatus = decision == ImportDraftDecision.SAVED_TO_DRAFT ? "DRAFT_READY" : "REVIEW_BLOCKED";
        for (ImportedWorkEntry entry : file.entries()) {
            insertImportWorkEntry(connection, batchId, importedFileId, entry, entrySaveStatus);
        }

        int savedEntries = decision == ImportDraftDecision.SAVED_TO_DRAFT ? file.entries().size() : 0;
        String message = decision == ImportDraftDecision.SAVED_TO_DRAFT
                ? "File staged as draft. It is not posted to final work entries yet."
                : "File stored for review only. It has parser errors and must be approved/corrected later.";

        return new ImportDraftFileResult(file.sourcePath(), file.status(), decision, savedEntries, message);
    }

    private boolean alreadyImported(Connection connection, String sourcePathKey, String fileHash) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                SELECT id
                FROM imported_files
                WHERE source_path_key = ? AND file_hash = ?
                FETCH FIRST 1 ROW ONLY
                """)) {
            statement.setString(1, sourcePathKey);
            statement.setString(2, fileHash);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next();
            }
        }
    }

    private void insertImportBatch(
            Connection connection,
            UUID batchId,
            FolderImportPreview preview,
            ImportBatchStatus batchStatus
    ) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                INSERT INTO import_batches (id, root_folder, status, total_files, total_entries)
                VALUES (?, ?, ?, ?, ?)
                """)) {
            statement.setString(1, batchId.toString());
            statement.setString(2, normalizedPath(preview.rootFolder()));
            statement.setString(3, batchStatus.name());
            statement.setInt(4, preview.totalTextFiles());
            statement.setInt(5, preview.totalEntries());
            statement.executeUpdate();
        }
    }

    private void insertImportedFile(
            Connection connection,
            UUID batchId,
            UUID importedFileId,
            ParsedTimesheetFile file,
            String sourcePath,
            String sourcePathKey,
            String fileHash,
            ImportDraftDecision decision
    ) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                INSERT INTO imported_files (
                    id,
                    batch_id,
                    source_path,
                    source_path_key,
                    source_file_name,
                    file_hash,
                    parser_status,
                    draft_decision,
                    declared_start_date,
                    declared_end_date,
                    calculated_total_minutes,
                    declared_total_minutes,
                    raw_text
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """)) {
            statement.setString(1, importedFileId.toString());
            statement.setString(2, batchId.toString());
            statement.setString(3, sourcePath);
            statement.setString(4, sourcePathKey);
            statement.setString(5, file.sourcePath().getFileName().toString());
            statement.setString(6, fileHash);
            statement.setString(7, file.status().name());
            statement.setString(8, decision.name());
            setDate(statement, 9, file.declaredStartDate());
            setDate(statement, 10, file.declaredEndDate());
            statement.setInt(11, file.calculatedTotal().totalMinutes());
            if (file.declaredTotal().isPresent()) {
                statement.setInt(12, file.declaredTotal().get().totalMinutes());
            } else {
                statement.setNull(12, Types.INTEGER);
            }
            statement.setString(13, file.rawText());
            statement.executeUpdate();
        }
    }

    private void insertImportWorkEntry(
            Connection connection,
            UUID batchId,
            UUID importedFileId,
            ImportedWorkEntry entry,
            String saveStatus
    ) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                INSERT INTO import_work_entries (
                    id,
                    imported_file_id,
                    batch_id,
                    work_date,
                    day_of_week,
                    day_type,
                    daily_minutes,
                    cumulative_minutes,
                    raw_weekday_label,
                    normalized_weekday_label,
                    tags,
                    notes,
                    raw_line,
                    save_status
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """)) {
            statement.setString(1, UUID.randomUUID().toString());
            statement.setString(2, importedFileId.toString());
            statement.setString(3, batchId.toString());
            statement.setDate(4, Date.valueOf(entry.workDate()));
            statement.setString(5, entry.dayOfWeek().name());
            statement.setString(6, entry.dayType().name());
            statement.setInt(7, entry.dailyDuration().totalMinutes());
            if (entry.cumulativeDuration().isPresent()) {
                statement.setInt(8, entry.cumulativeDuration().get().totalMinutes());
            } else {
                statement.setNull(8, Types.INTEGER);
            }
            statement.setString(9, entry.rawWeekdayLabel());
            statement.setString(10, entry.normalizedWeekdayLabel());
            statement.setString(11, serializeTags(entry));
            statement.setString(12, entry.notes());
            statement.setString(13, entry.rawLine());
            statement.setString(14, saveStatus);
            statement.executeUpdate();
        }
    }

    private void insertValidationIssue(
            Connection connection,
            UUID batchId,
            UUID importedFileId,
            ValidationIssue issue
    ) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                INSERT INTO validation_issues (
                    id,
                    batch_id,
                    imported_file_id,
                    severity,
                    code,
                    field_name,
                    message
                ) VALUES (?, ?, ?, ?, ?, ?, ?)
                """)) {
            statement.setString(1, UUID.randomUUID().toString());
            statement.setString(2, batchId.toString());
            if (importedFileId == null) {
                statement.setNull(3, Types.VARCHAR);
            } else {
                statement.setString(3, importedFileId.toString());
            }
            statement.setString(4, issue.severity().name());
            statement.setString(5, issue.code());
            statement.setString(6, issue.field());
            statement.setString(7, issue.message());
            statement.executeUpdate();
        }
    }

    private void insertAuditLog(
            Connection connection,
            String eventType,
            String eventSummary,
            String entityType,
            UUID entityId
    ) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                INSERT INTO audit_logs (id, event_type, event_summary, entity_type, entity_id)
                VALUES (?, ?, ?, ?, ?)
                """)) {
            statement.setString(1, UUID.randomUUID().toString());
            statement.setString(2, eventType);
            statement.setString(3, eventSummary);
            statement.setString(4, entityType);
            statement.setString(5, entityId.toString());
            statement.executeUpdate();
        }
    }

    private void setDate(PreparedStatement statement, int index, Optional<java.time.LocalDate> date) throws SQLException {
        if (date.isPresent()) {
            statement.setDate(index, Date.valueOf(date.get()));
        } else {
            statement.setNull(index, Types.DATE);
        }
    }

    private String serializeTags(ImportedWorkEntry entry) {
        return entry.tags().stream()
                .sorted(Comparator.naturalOrder())
                .collect(Collectors.joining(";"));
    }

    private String normalizedPath(Path path) {
        return path.toAbsolutePath().normalize().toString();
    }

    private String sha256(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is required but not available.", exception);
        }
    }
}
