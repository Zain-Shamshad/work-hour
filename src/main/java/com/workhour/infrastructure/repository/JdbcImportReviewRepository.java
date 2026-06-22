package com.workhour.infrastructure.repository;

import com.workhour.application.repository.ImportReviewRepository;
import com.workhour.domain.importing.ImportApprovalResult;
import com.workhour.domain.importing.ImportConflictResolutionStrategy;
import com.workhour.domain.importing.ImportBatchStatus;
import com.workhour.domain.importing.ImportBatchSummary;
import com.workhour.domain.importing.ImportDraftDecision;
import com.workhour.domain.importing.ImportEntryCorrectionCommand;
import com.workhour.domain.importing.ImportEntryCorrectionResult;
import com.workhour.domain.importing.ImportFileReviewRow;
import com.workhour.domain.importing.ImportFileStatus;
import com.workhour.domain.importing.ImportWorkEntryDraft;
import com.workhour.domain.importing.ImportWorkEntryStatus;
import com.workhour.domain.model.DayType;
import com.workhour.domain.value.WorkDuration;
import com.workhour.infrastructure.database.DatabaseManager;

import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.LinkedHashSet;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

public final class JdbcImportReviewRepository implements ImportReviewRepository {

    private final DatabaseManager databaseManager;

    public JdbcImportReviewRepository(DatabaseManager databaseManager) {
        this.databaseManager = Objects.requireNonNull(databaseManager, "databaseManager cannot be null");
        this.databaseManager.initializeSchema();
    }

    @Override
    public List<ImportBatchSummary> findRecentBatches(int limit) {
        int safeLimit = Math.max(1, Math.min(limit, 500));
        try (Connection connection = databaseManager.openConnection();
             PreparedStatement statement = connection.prepareStatement("""
                     SELECT
                         b.id,
                         b.root_folder,
                         b.status,
                         b.total_files,
                         b.total_entries,
                         b.created_at,
                         (SELECT COUNT(*) FROM imported_files f WHERE f.batch_id = b.id AND f.draft_decision = 'SAVED_TO_DRAFT') AS draft_ready_files,
                         (SELECT COUNT(*) FROM imported_files f WHERE f.batch_id = b.id AND f.draft_decision = 'BLOCKED_NEEDS_REVIEW') AS review_blocked_files,
                         (SELECT COUNT(*) FROM import_work_entries e WHERE e.batch_id = b.id AND e.save_status = 'DRAFT_READY') AS draft_ready_entries,
                         (SELECT COUNT(*) FROM import_work_entries e WHERE e.batch_id = b.id AND e.save_status = 'REVIEW_BLOCKED') AS review_blocked_entries,
                         (SELECT COUNT(*) FROM import_work_entries e WHERE e.batch_id = b.id AND e.save_status = 'APPROVED') AS approved_entries,
                         (SELECT COUNT(*) FROM import_work_entries e WHERE e.batch_id = b.id AND e.save_status = 'SKIPPED_EXISTING') AS skipped_existing_entries
                     FROM import_batches b
                     ORDER BY b.created_at DESC
                     LIMIT ?
                     """)) {
            statement.setInt(1, safeLimit);
            try (ResultSet resultSet = statement.executeQuery()) {
                List<ImportBatchSummary> batches = new ArrayList<>();
                while (resultSet.next()) {
                    batches.add(new ImportBatchSummary(
                            uuid(resultSet, "id"),
                            resultSet.getString("root_folder"),
                            ImportBatchStatus.valueOf(resultSet.getString("status")),
                            resultSet.getInt("total_files"),
                            resultSet.getInt("total_entries"),
                            resultSet.getInt("draft_ready_files"),
                            resultSet.getInt("review_blocked_files"),
                            resultSet.getInt("draft_ready_entries"),
                            resultSet.getInt("review_blocked_entries"),
                            resultSet.getInt("approved_entries"),
                            resultSet.getInt("skipped_existing_entries"),
                            localDateTime(resultSet.getTimestamp("created_at"))
                    ));
                }
                return batches;
            }
        } catch (SQLException exception) {
            throw new IllegalStateException("Unable to load import batches.", exception);
        }
    }

    @Override
    public List<ImportFileReviewRow> findFilesForBatch(UUID batchId) {
        Objects.requireNonNull(batchId, "batchId cannot be null");
        try (Connection connection = databaseManager.openConnection();
             PreparedStatement statement = connection.prepareStatement("""
                     SELECT
                         f.id,
                         f.batch_id,
                         f.source_file_name,
                         f.source_path,
                         f.parser_status,
                         f.draft_decision,
                         f.declared_start_date,
                         f.declared_end_date,
                         f.calculated_total_minutes,
                         f.declared_total_minutes,
                         (SELECT COUNT(*) FROM import_work_entries e WHERE e.imported_file_id = f.id) AS entry_count,
                         (SELECT COUNT(*) FROM validation_issues v WHERE v.imported_file_id = f.id) AS issue_count
                     FROM imported_files f
                     WHERE f.batch_id = ?
                     ORDER BY f.declared_start_date, f.source_file_name
                     """)) {
            statement.setString(1, batchId.toString());
            try (ResultSet resultSet = statement.executeQuery()) {
                List<ImportFileReviewRow> files = new ArrayList<>();
                while (resultSet.next()) {
                    files.add(new ImportFileReviewRow(
                            uuid(resultSet, "id"),
                            uuid(resultSet, "batch_id"),
                            resultSet.getString("source_file_name"),
                            resultSet.getString("source_path"),
                            ImportFileStatus.valueOf(resultSet.getString("parser_status")),
                            ImportDraftDecision.valueOf(resultSet.getString("draft_decision")),
                            optionalLocalDate(resultSet, "declared_start_date"),
                            optionalLocalDate(resultSet, "declared_end_date"),
                            WorkDuration.ofMinutes(resultSet.getInt("calculated_total_minutes")),
                            optionalDuration(resultSet, "declared_total_minutes"),
                            resultSet.getInt("entry_count"),
                            resultSet.getInt("issue_count")
                    ));
                }
                return files;
            }
        } catch (SQLException exception) {
            throw new IllegalStateException("Unable to load imported files for batch " + batchId + ".", exception);
        }
    }

    @Override
    public List<ImportWorkEntryDraft> findEntriesForFile(UUID importedFileId) {
        Objects.requireNonNull(importedFileId, "importedFileId cannot be null");
        try (Connection connection = databaseManager.openConnection();
             PreparedStatement statement = connection.prepareStatement("""
                     SELECT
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
                     FROM import_work_entries
                     WHERE imported_file_id = ?
                     ORDER BY work_date, created_at
                     """)) {
            statement.setString(1, importedFileId.toString());
            try (ResultSet resultSet = statement.executeQuery()) {
                List<ImportWorkEntryDraft> entries = new ArrayList<>();
                while (resultSet.next()) {
                    entries.add(mapDraftEntry(resultSet));
                }
                return entries;
            }
        } catch (SQLException exception) {
            throw new IllegalStateException("Unable to load draft entries for imported file " + importedFileId + ".", exception);
        }
    }

    @Override
    public ImportApprovalResult approveSafeEntries(UUID batchId, ImportConflictResolutionStrategy conflictStrategy) {
        Objects.requireNonNull(batchId, "batchId cannot be null");
        Objects.requireNonNull(conflictStrategy, "conflictStrategy cannot be null");

        int approvedEntries = 0;
        int skippedExistingEntries = 0;
        int replacedExistingEntries = 0;
        int mergedTagEntries = 0;
        int keptBothEntries = 0;
        int heldForUserDecisionEntries = 0;

        try (Connection connection = databaseManager.openConnection()) {
            boolean oldAutoCommit = connection.getAutoCommit();
            connection.setAutoCommit(false);

            try {
                String profileId = currentProfileId(connection);
                List<ImportWorkEntryDraft> draftEntries = findDraftReadyEntries(connection, batchId);
                for (ImportWorkEntryDraft draftEntry : draftEntries) {
                    Optional<String> existingEntryId = findExistingWorkEntryId(connection, profileId, draftEntry.workDate());
                    if (existingEntryId.isEmpty()) {
                        insertFinalWorkEntry(connection, draftEntry, 1, conflictStrategy, profileId);
                        updateDraftEntryStatus(connection, draftEntry.draftEntryId(), ImportWorkEntryStatus.APPROVED);
                        approvedEntries++;
                        continue;
                    }

                    switch (conflictStrategy) {
                        case SKIP_EXISTING -> {
                            updateDraftEntryStatus(connection, draftEntry.draftEntryId(), ImportWorkEntryStatus.SKIPPED_EXISTING);
                            skippedExistingEntries++;
                        }
                        case REPLACE_EXISTING -> {
                            replaceExistingWorkEntry(connection, existingEntryId.get(), draftEntry, conflictStrategy);
                            updateDraftEntryStatus(connection, draftEntry.draftEntryId(), ImportWorkEntryStatus.APPROVED);
                            replacedExistingEntries++;
                        }
                        case MERGE_TAGS -> {
                            mergeDraftTagsIntoExistingWorkEntry(connection, existingEntryId.get(), draftEntry, conflictStrategy);
                            updateDraftEntryStatus(connection, draftEntry.draftEntryId(), ImportWorkEntryStatus.APPROVED);
                            mergedTagEntries++;
                        }
                        case KEEP_BOTH_AS_VERSION -> {
                            int nextVersion = nextEntryVersion(connection, profileId, draftEntry.workDate());
                            insertFinalWorkEntry(connection, draftEntry, nextVersion, conflictStrategy, profileId);
                            updateDraftEntryStatus(connection, draftEntry.draftEntryId(), ImportWorkEntryStatus.APPROVED);
                            keptBothEntries++;
                        }
                        case ASK_USER -> {
                            heldForUserDecisionEntries++;
                            insertConflictHoldIssue(connection, draftEntry, existingEntryId.get());
                        }
                    }
                }

                int blockedReviewEntries = countEntriesByStatus(connection, batchId, ImportWorkEntryStatus.REVIEW_BLOCKED);
                int remainingDraftEntries = countEntriesByStatus(connection, batchId, ImportWorkEntryStatus.DRAFT_READY);
                ImportBatchStatus newStatus = determineApprovalStatus(blockedReviewEntries, remainingDraftEntries, approvedEntries, skippedExistingEntries);
                updateBatchStatus(connection, batchId, newStatus);

                insertAuditLog(
                        connection,
                        "IMPORT_BATCH_APPROVED",
                        "Approved import batch safe entries. approved=" + approvedEntries
                                + ", skippedExisting=" + skippedExistingEntries
                                + ", replacedExisting=" + replacedExistingEntries
                                + ", mergedTags=" + mergedTagEntries
                                + ", keptBoth=" + keptBothEntries
                                + ", heldForUserDecision=" + heldForUserDecisionEntries
                                + ", strategy=" + conflictStrategy
                                + ", blockedReview=" + blockedReviewEntries
                                + ", remainingDraft=" + remainingDraftEntries + ".",
                        "import_batch",
                        batchId
                );

                connection.commit();
                connection.setAutoCommit(oldAutoCommit);

                return new ImportApprovalResult(
                        batchId,
                        newStatus,
                        approvedEntries,
                        skippedExistingEntries,
                        replacedExistingEntries,
                        mergedTagEntries,
                        keptBothEntries,
                        heldForUserDecisionEntries,
                        blockedReviewEntries,
                        remainingDraftEntries,
                        conflictStrategy
                );
            } catch (Exception exception) {
                connection.rollback();
                connection.setAutoCommit(oldAutoCommit);
                throw exception;
            }
        } catch (SQLException exception) {
            throw new IllegalStateException("Unable to approve import batch. No partial approval was committed.", exception);
        }
    }


    @Override
    public ImportEntryCorrectionResult correctDraftEntry(ImportEntryCorrectionCommand command) {
        Objects.requireNonNull(command, "command cannot be null");

        try (Connection connection = databaseManager.openConnection()) {
            boolean oldAutoCommit = connection.getAutoCommit();
            connection.setAutoCommit(false);

            try {
                ImportWorkEntryDraft existingEntry = findDraftEntryById(connection, command.draftEntryId())
                        .orElseThrow(() -> new IllegalArgumentException("Draft entry was not found: " + command.draftEntryId()));

                if (existingEntry.status() == ImportWorkEntryStatus.APPROVED
                        || existingEntry.status() == ImportWorkEntryStatus.SKIPPED_EXISTING) {
                    throw new IllegalStateException("Approved or skipped entries cannot be manually corrected. Create a new manual adjustment instead.");
                }

                updateDraftEntryCorrection(connection, existingEntry, command);
                insertCorrectionIssue(connection, existingEntry, command);

                int remainingBlockedInFile = countFileEntriesByStatus(connection, existingEntry.importedFileId(), ImportWorkEntryStatus.REVIEW_BLOCKED);
                int remainingBlockedInBatch = countEntriesByStatus(connection, existingEntry.batchId(), ImportWorkEntryStatus.REVIEW_BLOCKED);

                if (remainingBlockedInFile == 0) {
                    updateImportedFileDecision(connection, existingEntry.importedFileId(), ImportDraftDecision.SAVED_TO_DRAFT);
                }

                ImportBatchStatus newBatchStatus = determineStatusAfterCorrection(connection, existingEntry.batchId());
                updateBatchStatus(connection, existingEntry.batchId(), newBatchStatus);

                insertAuditLog(
                        connection,
                        "IMPORT_ENTRY_CORRECTED",
                        "Corrected import draft entry " + existingEntry.draftEntryId()
                                + " to date=" + command.workDate()
                                + ", duration=" + command.dailyDuration()
                                + ", dayType=" + command.dayType() + ".",
                        "import_work_entry",
                        existingEntry.draftEntryId()
                );

                connection.commit();
                connection.setAutoCommit(oldAutoCommit);

                return new ImportEntryCorrectionResult(
                        existingEntry.draftEntryId(),
                        existingEntry.importedFileId(),
                        existingEntry.batchId(),
                        command.workDate(),
                        ImportWorkEntryStatus.DRAFT_READY,
                        remainingBlockedInFile,
                        remainingBlockedInBatch
                );
            } catch (Exception exception) {
                connection.rollback();
                connection.setAutoCommit(oldAutoCommit);
                throw exception;
            }
        } catch (SQLException exception) {
            throw new IllegalStateException("Unable to correct import draft entry. No partial correction was committed.", exception);
        }
    }

    private List<ImportWorkEntryDraft> findDraftReadyEntries(Connection connection, UUID batchId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                SELECT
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
                FROM import_work_entries
                WHERE batch_id = ? AND save_status = 'DRAFT_READY'
                ORDER BY work_date, created_at
                """)) {
            statement.setString(1, batchId.toString());
            try (ResultSet resultSet = statement.executeQuery()) {
                List<ImportWorkEntryDraft> entries = new ArrayList<>();
                while (resultSet.next()) {
                    entries.add(mapDraftEntry(resultSet));
                }
                return entries;
            }
        }
    }

    private Optional<String> findExistingWorkEntryId(Connection connection, String profileId, LocalDate workDate) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                SELECT id
                FROM work_entries
                WHERE profile_id = ? AND work_date = ?
                ORDER BY entry_version DESC, created_at DESC
                LIMIT 1
                """)) {
            statement.setString(1, profileId);
            statement.setDate(2, Date.valueOf(workDate));
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next() ? Optional.of(resultSet.getString("id")) : Optional.empty();
            }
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

    private void insertFinalWorkEntry(
            Connection connection,
            ImportWorkEntryDraft draftEntry,
            int entryVersion,
            ImportConflictResolutionStrategy conflictStrategy,
            String profileId
    ) throws SQLException {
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
                    source_import_entry_id,
                    import_conflict_strategy,
                    active
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """)) {
            statement.setString(1, UUID.randomUUID().toString());
            statement.setString(2, profileId);
            statement.setDate(3, Date.valueOf(draftEntry.workDate()));
            statement.setString(4, draftEntry.dayType().name());
            statement.setInt(5, draftEntry.dailyDuration().totalMinutes());
            statement.setString(6, draftEntry.tags());
            statement.setString(7, draftEntry.notes());
            statement.setString(8, draftEntry.rawLine());
            statement.setInt(9, Math.max(1, entryVersion));
            statement.setString(10, draftEntry.draftEntryId().toString());
            statement.setString(11, conflictStrategy.name());
            statement.setBoolean(12, true);
            statement.executeUpdate();
        }
    }

    private void replaceExistingWorkEntry(
            Connection connection,
            String existingEntryId,
            ImportWorkEntryDraft draftEntry,
            ImportConflictResolutionStrategy conflictStrategy
    ) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                UPDATE work_entries
                SET
                    day_type = ?,
                    duration_minutes = ?,
                    tags = ?,
                    notes = ?,
                    raw_imported_value = ?,
                    source_import_entry_id = ?,
                    import_conflict_strategy = ?,
                    updated_at = CURRENT_TIMESTAMP
                WHERE id = ?
                """)) {
            statement.setString(1, draftEntry.dayType().name());
            statement.setInt(2, draftEntry.dailyDuration().totalMinutes());
            statement.setString(3, draftEntry.tags());
            statement.setString(4, appendConflictNote(draftEntry.notes(), "Existing entry replaced by approved import draft " + draftEntry.draftEntryId() + "."));
            statement.setString(5, draftEntry.rawLine());
            statement.setString(6, draftEntry.draftEntryId().toString());
            statement.setString(7, conflictStrategy.name());
            statement.setString(8, existingEntryId);
            statement.executeUpdate();
        }
    }

    private void mergeDraftTagsIntoExistingWorkEntry(
            Connection connection,
            String existingEntryId,
            ImportWorkEntryDraft draftEntry,
            ImportConflictResolutionStrategy conflictStrategy
    ) throws SQLException {
        ExistingWorkEntrySnapshot existing = loadExistingWorkEntrySnapshot(connection, existingEntryId)
                .orElseThrow(() -> new IllegalStateException("Existing work entry disappeared during merge: " + existingEntryId));

        String mergedTags = mergeDelimitedTags(existing.tags(), draftEntry.tags());
        String mergedNotes = appendConflictNote(existing.notes(), "Merged tags from import draft "
                + draftEntry.draftEntryId() + " for " + draftEntry.workDate() + ". Imported duration="
                + draftEntry.dailyDuration() + ". Existing duration was kept.");

        try (PreparedStatement statement = connection.prepareStatement("""
                UPDATE work_entries
                SET
                    tags = ?,
                    notes = ?,
                    source_import_entry_id = ?,
                    import_conflict_strategy = ?,
                    updated_at = CURRENT_TIMESTAMP
                WHERE id = ?
                """)) {
            statement.setString(1, mergedTags);
            statement.setString(2, mergedNotes);
            statement.setString(3, draftEntry.draftEntryId().toString());
            statement.setString(4, conflictStrategy.name());
            statement.setString(5, existingEntryId);
            statement.executeUpdate();
        }
    }

    private Optional<ExistingWorkEntrySnapshot> loadExistingWorkEntrySnapshot(Connection connection, String existingEntryId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                SELECT tags, notes
                FROM work_entries
                WHERE id = ?
                LIMIT 1
                """)) {
            statement.setString(1, existingEntryId);
            try (ResultSet resultSet = statement.executeQuery()) {
                if (!resultSet.next()) {
                    return Optional.empty();
                }
                return Optional.of(new ExistingWorkEntrySnapshot(resultSet.getString("tags"), resultSet.getString("notes")));
            }
        }
    }

    private String mergeDelimitedTags(String existingTags, String importedTags) {
        Set<String> merged = new LinkedHashSet<>();
        addTags(merged, existingTags);
        addTags(merged, importedTags);
        return String.join(", ", merged);
    }

    private void addTags(Set<String> target, String value) {
        if (value == null || value.isBlank()) {
            return;
        }
        for (String tag : value.split("[,;|]")) {
            String normalized = tag.strip();
            if (!normalized.isBlank()) {
                target.add(normalized);
            }
        }
    }

    private String appendConflictNote(String existingNotes, String noteToAppend) {
        if (existingNotes == null || existingNotes.isBlank()) {
            return noteToAppend;
        }
        return existingNotes.strip() + System.lineSeparator() + noteToAppend;
    }

    private void insertConflictHoldIssue(Connection connection, ImportWorkEntryDraft draftEntry, String existingEntryId) throws SQLException {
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
            statement.setString(2, draftEntry.batchId().toString());
            statement.setString(3, draftEntry.importedFileId().toString());
            statement.setString(4, "WARNING");
            statement.setString(5, "CONFLICT_HELD_FOR_USER_DECISION");
            statement.setString(6, "work_date");
            statement.setString(7, "Import draft entry " + draftEntry.draftEntryId()
                    + " conflicts with existing final work entry " + existingEntryId
                    + " for date " + draftEntry.workDate()
                    + ". It was left draft-ready because the selected strategy was Ask user later.");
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
        return "00000000-0000-0000-0000-000000000001";
    }

    private record ExistingWorkEntrySnapshot(String tags, String notes) {
    }

    private void updateDraftEntryStatus(Connection connection, UUID draftEntryId, ImportWorkEntryStatus status) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                UPDATE import_work_entries
                SET save_status = ?
                WHERE id = ?
                """)) {
            statement.setString(1, status.name());
            statement.setString(2, draftEntryId.toString());
            statement.executeUpdate();
        }
    }

    private int countEntriesByStatus(Connection connection, UUID batchId, ImportWorkEntryStatus status) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                SELECT COUNT(*)
                FROM import_work_entries
                WHERE batch_id = ? AND save_status = ?
                """)) {
            statement.setString(1, batchId.toString());
            statement.setString(2, status.name());
            try (ResultSet resultSet = statement.executeQuery()) {
                resultSet.next();
                return resultSet.getInt(1);
            }
        }
    }

    private ImportBatchStatus determineApprovalStatus(
            int blockedReviewEntries,
            int remainingDraftEntries,
            int approvedEntries,
            int skippedExistingEntries
    ) {
        boolean processedAnything = approvedEntries > 0 || skippedExistingEntries > 0;
        if (remainingDraftEntries > 0) {
            return blockedReviewEntries > 0 || processedAnything
                    ? ImportBatchStatus.PARTIALLY_APPROVED
                    : ImportBatchStatus.DRAFT;
        }
        if (blockedReviewEntries > 0) {
            return processedAnything ? ImportBatchStatus.PARTIALLY_APPROVED : ImportBatchStatus.REVIEW_REQUIRED;
        }
        return ImportBatchStatus.APPROVED;
    }

    private void updateBatchStatus(Connection connection, UUID batchId, ImportBatchStatus status) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                UPDATE import_batches
                SET status = ?
                WHERE id = ?
                """)) {
            statement.setString(1, status.name());
            statement.setString(2, batchId.toString());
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


    private Optional<ImportWorkEntryDraft> findDraftEntryById(Connection connection, UUID draftEntryId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                SELECT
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
                FROM import_work_entries
                WHERE id = ?
                LIMIT 1
                """)) {
            statement.setString(1, draftEntryId.toString());
            try (ResultSet resultSet = statement.executeQuery()) {
                if (resultSet.next()) {
                    return Optional.of(mapDraftEntry(resultSet));
                }
                return Optional.empty();
            }
        }
    }

    private void updateDraftEntryCorrection(
            Connection connection,
            ImportWorkEntryDraft existingEntry,
            ImportEntryCorrectionCommand command
    ) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                UPDATE import_work_entries
                SET
                    work_date = ?,
                    day_of_week = ?,
                    day_type = ?,
                    daily_minutes = ?,
                    cumulative_minutes = ?,
                    raw_weekday_label = ?,
                    normalized_weekday_label = ?,
                    tags = ?,
                    notes = ?,
                    raw_line = ?,
                    save_status = ?
                WHERE id = ?
                """)) {
            statement.setDate(1, Date.valueOf(command.workDate()));
            statement.setString(2, command.dayOfWeek().name());
            statement.setString(3, command.dayType().name());
            statement.setInt(4, command.dailyDuration().totalMinutes());
            if (command.cumulativeDuration().isPresent()) {
                statement.setInt(5, command.cumulativeDuration().get().totalMinutes());
            } else {
                statement.setNull(5, Types.INTEGER);
            }
            statement.setString(6, existingEntry.rawWeekdayLabel());
            statement.setString(7, command.normalizedWeekdayLabel());
            statement.setString(8, command.tags());
            statement.setString(9, command.notes());
            statement.setString(10, command.rawLine().isBlank() ? existingEntry.rawLine() : command.rawLine());
            statement.setString(11, ImportWorkEntryStatus.DRAFT_READY.name());
            statement.setString(12, existingEntry.draftEntryId().toString());
            statement.executeUpdate();
        }
    }

    private void insertCorrectionIssue(
            Connection connection,
            ImportWorkEntryDraft existingEntry,
            ImportEntryCorrectionCommand command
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
            statement.setString(2, existingEntry.batchId().toString());
            statement.setString(3, existingEntry.importedFileId().toString());
            statement.setString(4, "INFO");
            statement.setString(5, "MANUAL_CORRECTION_APPLIED");
            statement.setString(6, "import_work_entries." + existingEntry.draftEntryId());
            statement.setString(7, "Manual correction applied. Corrected date=" + command.workDate()
                    + ", duration=" + command.dailyDuration()
                    + ", dayType=" + command.dayType() + ".");
            statement.executeUpdate();
        }
    }

    private int countFileEntriesByStatus(Connection connection, UUID importedFileId, ImportWorkEntryStatus status) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                SELECT COUNT(*)
                FROM import_work_entries
                WHERE imported_file_id = ? AND save_status = ?
                """)) {
            statement.setString(1, importedFileId.toString());
            statement.setString(2, status.name());
            try (ResultSet resultSet = statement.executeQuery()) {
                resultSet.next();
                return resultSet.getInt(1);
            }
        }
    }

    private void updateImportedFileDecision(Connection connection, UUID importedFileId, ImportDraftDecision decision) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                UPDATE imported_files
                SET draft_decision = ?
                WHERE id = ?
                """)) {
            statement.setString(1, decision.name());
            statement.setString(2, importedFileId.toString());
            statement.executeUpdate();
        }
    }

    private ImportBatchStatus determineStatusAfterCorrection(Connection connection, UUID batchId) throws SQLException {
        int blocked = countEntriesByStatus(connection, batchId, ImportWorkEntryStatus.REVIEW_BLOCKED);
        int draftReady = countEntriesByStatus(connection, batchId, ImportWorkEntryStatus.DRAFT_READY);
        int approved = countEntriesByStatus(connection, batchId, ImportWorkEntryStatus.APPROVED);
        int skipped = countEntriesByStatus(connection, batchId, ImportWorkEntryStatus.SKIPPED_EXISTING);

        if (blocked > 0 && (draftReady > 0 || approved > 0 || skipped > 0)) {
            return ImportBatchStatus.PARTIALLY_APPROVED;
        }
        if (blocked > 0) {
            return ImportBatchStatus.REVIEW_REQUIRED;
        }
        if (draftReady > 0) {
            return ImportBatchStatus.DRAFT;
        }
        return ImportBatchStatus.APPROVED;
    }

    private ImportWorkEntryDraft mapDraftEntry(ResultSet resultSet) throws SQLException {
        return new ImportWorkEntryDraft(
                uuid(resultSet, "id"),
                uuid(resultSet, "imported_file_id"),
                uuid(resultSet, "batch_id"),
                resultSet.getDate("work_date").toLocalDate(),
                DayOfWeek.valueOf(resultSet.getString("day_of_week")),
                DayType.valueOf(resultSet.getString("day_type")),
                WorkDuration.ofMinutes(resultSet.getInt("daily_minutes")),
                optionalDuration(resultSet, "cumulative_minutes"),
                resultSet.getString("raw_weekday_label"),
                resultSet.getString("normalized_weekday_label"),
                resultSet.getString("tags"),
                resultSet.getString("notes"),
                resultSet.getString("raw_line"),
                ImportWorkEntryStatus.valueOf(resultSet.getString("save_status"))
        );
    }

    private UUID uuid(ResultSet resultSet, String column) throws SQLException {
        return UUID.fromString(resultSet.getString(column));
    }

    private Optional<LocalDate> optionalLocalDate(ResultSet resultSet, String column) throws SQLException {
        Date date = resultSet.getDate(column);
        return date == null ? Optional.empty() : Optional.of(date.toLocalDate());
    }

    private Optional<WorkDuration> optionalDuration(ResultSet resultSet, String column) throws SQLException {
        int minutes = resultSet.getInt(column);
        if (resultSet.wasNull()) {
            return Optional.empty();
        }
        return Optional.of(WorkDuration.ofMinutes(minutes));
    }

    private LocalDateTime localDateTime(Timestamp timestamp) {
        return timestamp == null ? LocalDateTime.now() : timestamp.toLocalDateTime();
    }
}
