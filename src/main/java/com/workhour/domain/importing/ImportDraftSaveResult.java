package com.workhour.domain.importing;

import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

public final class ImportDraftSaveResult {

    private final UUID batchId;
    private final ImportBatchStatus batchStatus;
    private final List<ImportDraftFileResult> fileResults;

    public ImportDraftSaveResult(UUID batchId, ImportBatchStatus batchStatus, List<ImportDraftFileResult> fileResults) {
        this.batchId = Objects.requireNonNull(batchId, "batchId cannot be null");
        this.batchStatus = Objects.requireNonNull(batchStatus, "batchStatus cannot be null");
        this.fileResults = fileResults == null ? List.of() : Collections.unmodifiableList(List.copyOf(fileResults));
    }

    public UUID batchId() {
        return batchId;
    }

    public ImportBatchStatus batchStatus() {
        return batchStatus;
    }

    public List<ImportDraftFileResult> fileResults() {
        return fileResults;
    }

    public int totalFiles() {
        return fileResults.size();
    }

    public long savedFiles() {
        return fileResults.stream().filter(result -> result.decision() == ImportDraftDecision.SAVED_TO_DRAFT).count();
    }

    public long skippedDuplicates() {
        return fileResults.stream().filter(result -> result.decision() == ImportDraftDecision.SKIPPED_DUPLICATE).count();
    }

    public long blockedForReview() {
        return fileResults.stream().filter(result -> result.decision() == ImportDraftDecision.BLOCKED_NEEDS_REVIEW).count();
    }

    public long failedFiles() {
        return fileResults.stream().filter(result -> result.decision() == ImportDraftDecision.FAILED).count();
    }

    public int savedEntries() {
        return fileResults.stream().mapToInt(ImportDraftFileResult::savedEntries).sum();
    }
}
