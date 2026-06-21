package com.workhour.application.repository;

import com.workhour.domain.importing.ImportApprovalResult;
import com.workhour.domain.importing.ImportConflictResolutionStrategy;
import com.workhour.domain.importing.ImportEntryCorrectionCommand;
import com.workhour.domain.importing.ImportEntryCorrectionResult;
import com.workhour.domain.importing.ImportBatchSummary;
import com.workhour.domain.importing.ImportFileReviewRow;
import com.workhour.domain.importing.ImportWorkEntryDraft;

import java.util.List;
import java.util.UUID;

public interface ImportReviewRepository {

    List<ImportBatchSummary> findRecentBatches(int limit);

    List<ImportFileReviewRow> findFilesForBatch(UUID batchId);

    List<ImportWorkEntryDraft> findEntriesForFile(UUID importedFileId);

    ImportApprovalResult approveSafeEntries(UUID batchId, ImportConflictResolutionStrategy conflictStrategy);

    ImportEntryCorrectionResult correctDraftEntry(ImportEntryCorrectionCommand command);
}

