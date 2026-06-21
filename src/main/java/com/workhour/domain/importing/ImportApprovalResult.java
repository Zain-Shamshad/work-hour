package com.workhour.domain.importing;

import java.util.Objects;
import java.util.UUID;

public record ImportApprovalResult(
        UUID batchId,
        ImportBatchStatus batchStatus,
        int approvedEntries,
        int skippedExistingEntries,
        int replacedExistingEntries,
        int mergedTagEntries,
        int keptBothEntries,
        int heldForUserDecisionEntries,
        int blockedReviewEntries,
        int remainingDraftEntries,
        ImportConflictResolutionStrategy conflictStrategy
) {
    public ImportApprovalResult {
        Objects.requireNonNull(batchId, "batchId cannot be null");
        Objects.requireNonNull(batchStatus, "batchStatus cannot be null");
        Objects.requireNonNull(conflictStrategy, "conflictStrategy cannot be null");
        if (approvedEntries < 0
                || skippedExistingEntries < 0
                || replacedExistingEntries < 0
                || mergedTagEntries < 0
                || keptBothEntries < 0
                || heldForUserDecisionEntries < 0
                || blockedReviewEntries < 0
                || remainingDraftEntries < 0) {
            throw new IllegalArgumentException("Approval result counts cannot be negative.");
        }
    }

    public int processedEntries() {
        return approvedEntries
                + skippedExistingEntries
                + replacedExistingEntries
                + mergedTagEntries
                + keptBothEntries;
    }
}
