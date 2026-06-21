package com.workhour.infrastructure.importer;

import com.workhour.application.importing.FolderImportPreviewer;
import com.workhour.domain.importing.FolderImportPreview;
import com.workhour.domain.importing.ImportSourceType;
import com.workhour.domain.importing.ParsedTimesheetFile;
import com.workhour.domain.validation.ValidationIssue;
import com.workhour.domain.value.WorkDuration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

public final class HoursFolderImporter implements FolderImportPreviewer {

    private static final Logger LOGGER = LoggerFactory.getLogger(HoursFolderImporter.class);

    private final TimesheetFileParser timesheetFileParser;

    public HoursFolderImporter() {
        this(new TimesheetFileParser());
    }

    public HoursFolderImporter(TimesheetFileParser timesheetFileParser) {
        this.timesheetFileParser = timesheetFileParser;
    }

    @Override
    public FolderImportPreview preview(Path rootFolder) {
        List<ValidationIssue> folderIssues = new ArrayList<>();
        List<ParsedTimesheetFile> files = new ArrayList<>();

        if (rootFolder == null) {
            folderIssues.add(ValidationIssue.error(
                    "ROOT_FOLDER_REQUIRED",
                    "rootFolder",
                    "Select the Hours root folder before importing."
            ));
            return new FolderImportPreview(Path.of("."), files, folderIssues);
        }

        if (!Files.exists(rootFolder)) {
            folderIssues.add(ValidationIssue.error(
                    "ROOT_FOLDER_NOT_FOUND",
                    "rootFolder",
                    "The selected folder does not exist: " + rootFolder
            ));
            return new FolderImportPreview(rootFolder, files, folderIssues);
        }

        if (!Files.isDirectory(rootFolder)) {
            folderIssues.add(ValidationIssue.error(
                    "ROOT_FOLDER_NOT_DIRECTORY",
                    "rootFolder",
                    "The selected path is not a folder: " + rootFolder
            ));
            return new FolderImportPreview(rootFolder, files, folderIssues);
        }

        try (var stream = Files.walk(rootFolder)) {
            stream.filter(Files::isRegularFile)
                    .filter(path -> !isInsideReceiptsFolder(rootFolder, path))
                    .sorted(Comparator.naturalOrder())
                    .forEach(path -> inspectFile(rootFolder, path, files, folderIssues));
        } catch (IOException exception) {
            LOGGER.error("Folder import scan failed for {}", rootFolder, exception);
            folderIssues.add(ValidationIssue.error(
                    "FOLDER_SCAN_FAILED",
                    "rootFolder",
                    "The folder could not be scanned: " + exception.getMessage()
            ));
        }

        if (files.isEmpty()) {
            folderIssues.add(ValidationIssue.warning(
                    "NO_TEXT_FILES_FOUND",
                    "rootFolder",
                    "No .txt timesheet files were found. Image receipts are intentionally ignored by the parser."
            ));
        }

        return new FolderImportPreview(rootFolder, files, folderIssues);
    }

    private void inspectFile(
            Path rootFolder,
            Path file,
            List<ParsedTimesheetFile> files,
            List<ValidationIssue> folderIssues
    ) {
        ImportSourceType sourceType = detectSourceType(file);
        if (sourceType == ImportSourceType.TEXT_FILE) {
            files.add(timesheetFileParser.parse(rootFolder, file));
            return;
        }

        if (sourceType == ImportSourceType.IMAGE_RECEIPT) {
            folderIssues.add(ValidationIssue.info(
                    "IMAGE_RECEIPT_SKIPPED",
                    relativize(rootFolder, file),
                    "Image receipt skipped. OCR is intentionally not used in the import pipeline; keep receipts as attachments later if needed."
            ));
            return;
        }

        folderIssues.add(ValidationIssue.info(
                "UNSUPPORTED_FILE_SKIPPED",
                relativize(rootFolder, file),
                "Unsupported file skipped: " + file.getFileName()
        ));
    }

    private ImportSourceType detectSourceType(Path file) {
        String name = file.getFileName().toString().toLowerCase(Locale.ROOT);
        if (name.endsWith(".txt")) {
            return ImportSourceType.TEXT_FILE;
        }
        if (name.endsWith(".png") || name.endsWith(".jpg") || name.endsWith(".jpeg") || name.endsWith(".webp")) {
            return ImportSourceType.IMAGE_RECEIPT;
        }
        return ImportSourceType.UNSUPPORTED;
    }

    private boolean isInsideReceiptsFolder(Path rootFolder, Path file) {
        Path relative = rootFolder.toAbsolutePath().normalize().relativize(file.toAbsolutePath().normalize());
        for (Path part : relative) {
            if (part.toString().equalsIgnoreCase("Receipts")) {
                return true;
            }
        }
        return false;
    }

    private String relativize(Path rootFolder, Path file) {
        try {
            return rootFolder.toAbsolutePath().normalize().relativize(file.toAbsolutePath().normalize()).toString();
        } catch (IllegalArgumentException exception) {
            return file.toString();
        }
    }
}
