package com.workhour.domain.importing;

import com.workhour.domain.value.WorkDuration;

import java.time.LocalDate;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

public record ImportFileReviewRow(
        UUID importedFileId,
        UUID batchId,
        String sourceFileName,
        String sourcePath,
        ImportFileStatus parserStatus,
        ImportDraftDecision draftDecision,
        Optional<LocalDate> declaredStartDate,
        Optional<LocalDate> declaredEndDate,
        WorkDuration calculatedTotal,
        Optional<WorkDuration> declaredTotal,
        int entryCount,
        int issueCount
) {
    public ImportFileReviewRow {
        Objects.requireNonNull(importedFileId, "importedFileId cannot be null");
        Objects.requireNonNull(batchId, "batchId cannot be null");
        sourceFileName = sourceFileName == null ? "" : sourceFileName;
        sourcePath = sourcePath == null ? "" : sourcePath;
        Objects.requireNonNull(parserStatus, "parserStatus cannot be null");
        Objects.requireNonNull(draftDecision, "draftDecision cannot be null");
        declaredStartDate = declaredStartDate == null ? Optional.empty() : declaredStartDate;
        declaredEndDate = declaredEndDate == null ? Optional.empty() : declaredEndDate;
        calculatedTotal = calculatedTotal == null ? WorkDuration.zero() : calculatedTotal;
        declaredTotal = declaredTotal == null ? Optional.empty() : declaredTotal;
        if (entryCount < 0 || issueCount < 0) {
            throw new IllegalArgumentException("File review counts cannot be negative.");
        }
    }

    public String dateRangeText() {
        if (declaredStartDate.isPresent() && declaredEndDate.isPresent()) {
            return declaredStartDate.get() + " to " + declaredEndDate.get();
        }
        return "Unknown";
    }
}
