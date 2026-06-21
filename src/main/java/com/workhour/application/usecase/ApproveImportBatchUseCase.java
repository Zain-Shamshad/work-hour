package com.workhour.application.usecase;

import com.workhour.application.repository.ImportReviewRepository;
import com.workhour.domain.importing.ImportApprovalResult;
import com.workhour.domain.importing.ImportConflictResolutionStrategy;

import java.util.Objects;
import java.util.UUID;

public final class ApproveImportBatchUseCase {

    private final ImportReviewRepository repository;

    public ApproveImportBatchUseCase(ImportReviewRepository repository) {
        this.repository = Objects.requireNonNull(repository, "repository cannot be null");
    }

    public ImportApprovalResult approveSafeEntries(UUID batchId) {
        return approveSafeEntries(batchId, ImportConflictResolutionStrategy.SKIP_EXISTING);
    }

    public ImportApprovalResult approveSafeEntries(UUID batchId, ImportConflictResolutionStrategy conflictStrategy) {
        return repository.approveSafeEntries(
                Objects.requireNonNull(batchId, "batchId cannot be null"),
                Objects.requireNonNull(conflictStrategy, "conflictStrategy cannot be null")
        );
    }
}
