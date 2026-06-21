package com.workhour.infrastructure.importer;

import com.workhour.domain.importing.FolderImportPreview;
import com.workhour.domain.importing.ImportFileStatus;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;

class HoursFolderImporterTest {

    @TempDir
    Path tempDir;

    @Test
    void scansTextFilesAndSkipsReceiptImages() throws Exception {
        Path root = tempDir.resolve("Hours");
        Path monthFolder = root.resolve("2026").resolve("6. June");
        Path receipts = monthFolder.resolve("Receipts");
        Files.createDirectories(receipts);
        Files.writeString(monthFolder.resolve("15 - 19.txt"), """
                Monday   : 06:00 > 06:00
                Tuesday  : 05:10 > 11:10
                Total    : 11:10
                """);
        Files.writeString(receipts.resolve("ignored.txt"), "This file is inside Receipts and should be skipped.");
        Files.write(receipts.resolve("receipt.png"), new byte[] {1, 2, 3});

        FolderImportPreview preview = new HoursFolderImporter().preview(root);

        assertEquals(1, preview.totalTextFiles());
        assertEquals(2, preview.totalEntries());
        assertEquals(1, preview.countByStatus(ImportFileStatus.SUCCESS));
    }
}
