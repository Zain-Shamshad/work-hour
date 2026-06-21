package com.workhour.application.repository;

import com.workhour.domain.importing.FolderImportPreview;
import com.workhour.domain.importing.ImportDraftSaveResult;

public interface ImportDraftRepository {

    ImportDraftSaveResult savePreviewAsDraft(FolderImportPreview preview);
}
