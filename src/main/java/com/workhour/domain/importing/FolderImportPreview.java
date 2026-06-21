package com.workhour.domain.importing;

import com.workhour.domain.validation.ValidationIssue;

import java.nio.file.Path;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

public final class FolderImportPreview {

    private final Path rootFolder;
    private final List<ParsedTimesheetFile> parsedFiles;
    private final List<ValidationIssue> folderIssues;

    public FolderImportPreview(Path rootFolder, List<ParsedTimesheetFile> parsedFiles, List<ValidationIssue> folderIssues) {
        this.rootFolder = Objects.requireNonNull(rootFolder, "rootFolder cannot be null");
        this.parsedFiles = parsedFiles == null ? List.of() : Collections.unmodifiableList(List.copyOf(parsedFiles));
        this.folderIssues = folderIssues == null ? List.of() : Collections.unmodifiableList(List.copyOf(folderIssues));
    }

    public Path rootFolder() {
        return rootFolder;
    }

    public List<ParsedTimesheetFile> parsedFiles() {
        return parsedFiles;
    }

    public List<ValidationIssue> folderIssues() {
        return folderIssues;
    }

    public long countByStatus(ImportFileStatus status) {
        return parsedFiles.stream().filter(file -> file.status() == status).count();
    }

    public int totalTextFiles() {
        return parsedFiles.size();
    }

    public int totalEntries() {
        return parsedFiles.stream().mapToInt(file -> file.entries().size()).sum();
    }
}
