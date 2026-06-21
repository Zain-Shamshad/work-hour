package com.workhour.domain.importing;

import java.time.LocalDateTime;
import java.util.Objects;
import java.util.UUID;

public record ImportBatchSummary(
        UUID batchId,
        String rootFolder,
        ImportBatchStatus status,
        int totalFiles,
        int totalEntries,
        int draftReadyFiles,
        int reviewBlockedFiles,
        int draftReadyEntries,
        int reviewBlockedEntries,
        int approvedEntries,
        int skippedExistingEntries,
        LocalDateTime createdAt
) {
    public ImportBatchSummary {
        Objects.requireNonNull(batchId, "batchId cannot be null");
        rootFolder = rootFolder == null ? "" : rootFolder;
        Objects.requireNonNull(status, "status cannot be null");
        Objects.requireNonNull(createdAt, "createdAt cannot be null");
        if (totalFiles < 0 || totalEntries < 0 || draftReadyFiles < 0 || reviewBlockedFiles < 0
                || draftReadyEntries < 0 || reviewBlockedEntries < 0 || approvedEntries < 0
                || skippedExistingEntries < 0) {
            throw new IllegalArgumentException("Import batch counts cannot be negative.");
        }
    }

    public int remainingOpenEntries() {
        return draftReadyEntries + reviewBlockedEntries;
    }

    public boolean hasDraftReadyEntries() {
        return draftReadyEntries > 0;
    }
}
