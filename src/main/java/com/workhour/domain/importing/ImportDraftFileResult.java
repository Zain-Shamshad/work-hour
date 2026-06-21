package com.workhour.domain.importing;

import java.nio.file.Path;
import java.util.Objects;

public record ImportDraftFileResult(
        Path sourcePath,
        ImportFileStatus parserStatus,
        ImportDraftDecision decision,
        int savedEntries,
        String message
) {
    public ImportDraftFileResult {
        Objects.requireNonNull(sourcePath, "sourcePath cannot be null");
        Objects.requireNonNull(parserStatus, "parserStatus cannot be null");
        Objects.requireNonNull(decision, "decision cannot be null");
        if (savedEntries < 0) {
            throw new IllegalArgumentException("savedEntries cannot be negative.");
        }
        message = message == null ? "" : message;
    }

    public boolean saved() {
        return decision == ImportDraftDecision.SAVED_TO_DRAFT;
    }
}
