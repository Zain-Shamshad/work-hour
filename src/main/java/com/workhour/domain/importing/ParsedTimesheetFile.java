package com.workhour.domain.importing;

import com.workhour.domain.validation.IssueSeverity;
import com.workhour.domain.validation.ValidationIssue;
import com.workhour.domain.value.WorkDuration;

import java.nio.file.Path;
import java.time.LocalDate;
import java.time.Month;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

public final class ParsedTimesheetFile {

    private final Path sourcePath;
    private final ImportSourceType sourceType;
    private final Optional<Integer> year;
    private final Optional<Month> folderMonth;
    private final Optional<Month> fileNameMonth;
    private final Optional<LocalDate> declaredStartDate;
    private final Optional<LocalDate> declaredEndDate;
    private final List<ImportedWorkEntry> entries;
    private final WorkDuration calculatedTotal;
    private final Optional<WorkDuration> declaredTotal;
    private final List<ValidationIssue> issues;
    private final List<String> parsingAttempts;
    private final String rawText;

    public ParsedTimesheetFile(
            Path sourcePath,
            ImportSourceType sourceType,
            Optional<Integer> year,
            Optional<Month> folderMonth,
            Optional<Month> fileNameMonth,
            Optional<LocalDate> declaredStartDate,
            Optional<LocalDate> declaredEndDate,
            List<ImportedWorkEntry> entries,
            WorkDuration calculatedTotal,
            Optional<WorkDuration> declaredTotal,
            List<ValidationIssue> issues,
            List<String> parsingAttempts,
            String rawText
    ) {
        this.sourcePath = Objects.requireNonNull(sourcePath, "sourcePath cannot be null");
        this.sourceType = Objects.requireNonNull(sourceType, "sourceType cannot be null");
        this.year = year == null ? Optional.empty() : year;
        this.folderMonth = folderMonth == null ? Optional.empty() : folderMonth;
        this.fileNameMonth = fileNameMonth == null ? Optional.empty() : fileNameMonth;
        this.declaredStartDate = declaredStartDate == null ? Optional.empty() : declaredStartDate;
        this.declaredEndDate = declaredEndDate == null ? Optional.empty() : declaredEndDate;
        this.entries = entries == null ? List.of() : Collections.unmodifiableList(List.copyOf(entries));
        this.calculatedTotal = calculatedTotal == null ? WorkDuration.zero() : calculatedTotal;
        this.declaredTotal = declaredTotal == null ? Optional.empty() : declaredTotal;
        this.issues = issues == null ? List.of() : Collections.unmodifiableList(List.copyOf(issues));
        this.parsingAttempts = parsingAttempts == null ? List.of() : Collections.unmodifiableList(List.copyOf(parsingAttempts));
        this.rawText = rawText == null ? "" : rawText;
    }

    public Path sourcePath() {
        return sourcePath;
    }

    public ImportSourceType sourceType() {
        return sourceType;
    }

    public Optional<Integer> year() {
        return year;
    }

    public Optional<Month> folderMonth() {
        return folderMonth;
    }

    public Optional<Month> fileNameMonth() {
        return fileNameMonth;
    }

    public Optional<LocalDate> declaredStartDate() {
        return declaredStartDate;
    }

    public Optional<LocalDate> declaredEndDate() {
        return declaredEndDate;
    }

    public List<ImportedWorkEntry> entries() {
        return entries;
    }

    public WorkDuration calculatedTotal() {
        return calculatedTotal;
    }

    public Optional<WorkDuration> declaredTotal() {
        return declaredTotal;
    }

    public List<ValidationIssue> issues() {
        return issues;
    }

    public List<String> parsingAttempts() {
        return parsingAttempts;
    }

    public String rawText() {
        return rawText;
    }

    public ImportFileStatus status() {
        boolean hasErrors = issues.stream().anyMatch(issue -> issue.severity() == IssueSeverity.ERROR);
        boolean hasWarnings = issues.stream().anyMatch(issue -> issue.severity() == IssueSeverity.WARNING);

        if (hasErrors && entries.isEmpty()) {
            return ImportFileStatus.FAILED;
        }

        if (hasErrors) {
            return ImportFileStatus.NEEDS_REVIEW;
        }

        if (hasWarnings) {
            return ImportFileStatus.WARNING;
        }

        return ImportFileStatus.SUCCESS;
    }

    public boolean isSaveSafeWithoutReview() {
        return status() == ImportFileStatus.SUCCESS || status() == ImportFileStatus.WARNING;
    }
}
