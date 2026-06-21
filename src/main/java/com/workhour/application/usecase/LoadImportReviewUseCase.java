package com.workhour.application.usecase;

import com.workhour.application.repository.ImportReviewRepository;
import com.workhour.domain.importing.ImportBatchSummary;
import com.workhour.domain.importing.ImportFileReviewRow;
import com.workhour.domain.importing.ImportWorkEntryDraft;

import java.util.List;
import java.util.Objects;
import java.util.UUID;

public final class LoadImportReviewUseCase {

    private final ImportReviewRepository repository;

    public LoadImportReviewUseCase(ImportReviewRepository repository) {
        this.repository = Objects.requireNonNull(repository, "repository cannot be null");
    }

    public List<ImportBatchSummary> recentBatches(int limit) {
        return repository.findRecentBatches(limit);
    }

    public List<ImportFileReviewRow> filesForBatch(UUID batchId) {
        return repository.findFilesForBatch(Objects.requireNonNull(batchId, "batchId cannot be null"));
    }

    public List<ImportWorkEntryDraft> entriesForFile(UUID importedFileId) {
        return repository.findEntriesForFile(Objects.requireNonNull(importedFileId, "importedFileId cannot be null"));
    }
}
