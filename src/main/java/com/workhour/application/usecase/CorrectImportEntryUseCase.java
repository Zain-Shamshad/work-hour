package com.workhour.application.usecase;

import com.workhour.application.repository.ImportReviewRepository;
import com.workhour.domain.importing.ImportEntryCorrectionCommand;
import com.workhour.domain.importing.ImportEntryCorrectionResult;

import java.util.Objects;

public final class CorrectImportEntryUseCase {

    private final ImportReviewRepository repository;

    public CorrectImportEntryUseCase(ImportReviewRepository repository) {
        this.repository = Objects.requireNonNull(repository, "repository cannot be null");
    }

    public ImportEntryCorrectionResult execute(ImportEntryCorrectionCommand command) {
        Objects.requireNonNull(command, "command cannot be null");
        return repository.correctDraftEntry(command);
    }
}
