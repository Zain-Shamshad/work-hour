package com.workhour.domain.importing;

import java.time.LocalDate;
import java.util.Objects;
import java.util.UUID;

public record ImportEntryCorrectionResult(
        UUID draftEntryId,
        UUID importedFileId,
        UUID batchId,
        LocalDate correctedWorkDate,
        ImportWorkEntryStatus newStatus,
        int remainingReviewBlockedEntriesInFile,
        int remainingReviewBlockedEntriesInBatch
) {
    public ImportEntryCorrectionResult {
        Objects.requireNonNull(draftEntryId, "draftEntryId cannot be null");
        Objects.requireNonNull(importedFileId, "importedFileId cannot be null");
        Objects.requireNonNull(batchId, "batchId cannot be null");
        Objects.requireNonNull(correctedWorkDate, "correctedWorkDate cannot be null");
        Objects.requireNonNull(newStatus, "newStatus cannot be null");
        if (remainingReviewBlockedEntriesInFile < 0 || remainingReviewBlockedEntriesInBatch < 0) {
            throw new IllegalArgumentException("Remaining blocked counts cannot be negative.");
        }
    }
}
