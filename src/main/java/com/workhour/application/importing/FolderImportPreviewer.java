package com.workhour.application.importing;

import com.workhour.domain.importing.FolderImportPreview;

import java.nio.file.Path;

public interface FolderImportPreviewer {

    FolderImportPreview preview(Path rootFolder);
}
