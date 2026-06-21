package com.workhour.infrastructure.repository;

import com.workhour.application.usecase.PreviewFolderImportUseCase;
import com.workhour.application.usecase.SaveImportDraftUseCase;
import com.workhour.domain.importing.ImportDraftDecision;
import com.workhour.domain.importing.ImportDraftSaveResult;
import com.workhour.infrastructure.database.DatabaseManager;
import com.workhour.infrastructure.importer.HoursFolderImporter;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class JdbcImportDraftRepositoryTest {

    @TempDir
    Path tempDir;

    @Test
    void savePreviewAsDraftStagesSafeEntriesAndSkipsDuplicateSecondSave() throws Exception {
        Path root = tempDir.resolve("Hours");
        Path month = root.resolve("2026").resolve("6. June");
        Files.createDirectories(month);
        Files.writeString(month.resolve("15 - 19.txt"), """
                Monday   : 06:00 > 06:00
                Tuesady  : 05:10 > 11:10
                Wednesday: 06:00 > 17:10
                Thursday : 06:20 > 23:30
                Friday   : 06:10 > 29:40
                Total    : 29:40
                """);

        var previewUseCase = new PreviewFolderImportUseCase(new HoursFolderImporter());
        var preview = previewUseCase.execute(root);

        DatabaseManager databaseManager = new DatabaseManager(tempDir.resolve("db").resolve("workhour-test").toString());
        var repository = new JdbcImportDraftRepository(databaseManager);
        var saveUseCase = new SaveImportDraftUseCase(repository);

        ImportDraftSaveResult firstSave = saveUseCase.execute(preview);
        assertEquals(1, firstSave.totalFiles());
        assertEquals(1, firstSave.savedFiles());
        assertEquals(5, firstSave.savedEntries());
        assertEquals(ImportDraftDecision.SAVED_TO_DRAFT, firstSave.fileResults().get(0).decision());

        ImportDraftSaveResult secondSave = saveUseCase.execute(preview);
        assertEquals(1, secondSave.totalFiles());
        assertEquals(1, secondSave.skippedDuplicates());
        assertEquals(0, secondSave.savedEntries());
        assertEquals(ImportDraftDecision.SKIPPED_DUPLICATE, secondSave.fileResults().get(0).decision());

        try (Connection connection = databaseManager.openConnection(); Statement statement = connection.createStatement()) {
            assertEquals(2, count(statement, "import_batches"));
            assertEquals(1, count(statement, "imported_files"));
            assertEquals(5, count(statement, "import_work_entries"));
            assertTrue(count(statement, "validation_issues") >= 1, "Tuesady warning should be saved as a validation issue.");
            assertEquals(2, count(statement, "audit_logs"));
        }
    }

    private int count(Statement statement, String table) throws Exception {
        try (ResultSet resultSet = statement.executeQuery("SELECT COUNT(*) FROM " + table)) {
            resultSet.next();
            return resultSet.getInt(1);
        }
    }
}
