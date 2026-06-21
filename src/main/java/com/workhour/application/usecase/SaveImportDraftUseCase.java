package com.workhour.application.usecase;

import com.workhour.application.repository.ImportDraftRepository;
import com.workhour.domain.importing.FolderImportPreview;
import com.workhour.domain.importing.ImportDraftSaveResult;

import java.util.Objects;

public final class SaveImportDraftUseCase {

    private final ImportDraftRepository importDraftRepository;

    public SaveImportDraftUseCase(ImportDraftRepository importDraftRepository) {
        this.importDraftRepository = Objects.requireNonNull(importDraftRepository, "importDraftRepository cannot be null");
    }

    public ImportDraftSaveResult execute(FolderImportPreview preview) {
        Objects.requireNonNull(preview, "preview cannot be null");
        return importDraftRepository.savePreviewAsDraft(preview);
    }
}
