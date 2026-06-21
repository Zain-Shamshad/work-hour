package com.workhour.application.usecase;

import com.workhour.application.importing.FolderImportPreviewer;
import com.workhour.domain.importing.FolderImportPreview;

import java.nio.file.Path;
import java.util.Objects;

public final class PreviewFolderImportUseCase {

    private final FolderImportPreviewer previewer;

    public PreviewFolderImportUseCase(FolderImportPreviewer previewer) {
        this.previewer = Objects.requireNonNull(previewer, "previewer cannot be null");
    }

    public FolderImportPreview execute(Path rootFolder) {
        Objects.requireNonNull(rootFolder, "rootFolder cannot be null");
        return previewer.preview(rootFolder);
    }
}
