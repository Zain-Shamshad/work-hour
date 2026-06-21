package com.workhour.infrastructure.importer;

import com.workhour.domain.importing.ImportSourceType;
import com.workhour.domain.importing.ImportedWorkEntry;
import com.workhour.domain.importing.ParsedTimesheetFile;
import com.workhour.domain.model.DayType;
import com.workhour.domain.validation.ValidationIssue;
import com.workhour.domain.value.WorkDuration;

import java.io.IOException;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.Month;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class TimesheetFileParser {

    private static final Pattern DAY_LINE_PATTERN = Pattern.compile("^\\s*([A-Za-z]+)\\s*:\\s*(.*?)\\s*$");
    private static final Pattern TOTAL_LINE_PATTERN = Pattern.compile("^\\s*Total\\s*:\\s*(.*?)\\s*$", Pattern.CASE_INSENSITIVE);
    private static final Pattern DURATION_PATTERN = Pattern.compile("\\b(\\d{1,6}:\\d{2})\\b");
    private static final Pattern PARENTHETICAL_PATTERN = Pattern.compile("\\(([^)]*)\\)");

    private final TimesheetPathParser pathParser = new TimesheetPathParser();
    private final WeekdayResolver weekdayResolver = new WeekdayResolver();

    public ParsedTimesheetFile parse(Path rootFolder, Path sourceFile) {
        Objects.requireNonNull(sourceFile, "sourceFile cannot be null");

        TimesheetPathContext context = pathParser.parse(rootFolder, sourceFile);
        List<ValidationIssue> issues = new ArrayList<>(context.issues());
        List<String> attempts = new ArrayList<>(context.attempts());
        attempts.add("Attempt 4 - Content-driven parsing started for " + sourceFile.getFileName() + ".");

        String rawText;
        try {
            rawText = readText(sourceFile);
        } catch (IOException exception) {
            issues.add(ValidationIssue.error(
                    "FILE_READ_FAILED",
                    "sourceFile",
                    "The file could not be read: " + exception.getMessage()
            ));
            return failedFile(sourceFile, context, issues, attempts);
        }

        TextParseResult textParseResult = parseText(rawText, issues);
        if (textParseResult.rows.isEmpty()) {
            issues.add(ValidationIssue.error(
                    "NO_DAY_ROWS_FOUND",
                    "content",
                    "No weekday rows were found in the file."
            ));
        }

        List<AssignedDayRow> assignedRows = assignDates(context, textParseResult.rows, issues, attempts);
        List<ImportedWorkEntry> entries = toEntries(assignedRows, issues);
        WorkDuration calculatedTotal = calculateTotal(entries);

        validateDuplicateDates(entries, issues);
        validateCumulativeTotals(entries, issues);
        validateDeclaredTotal(textParseResult.declaredTotal, calculatedTotal, issues);
        validateDeclaredRange(context, entries, issues);
        validateMissingWeekdays(context, entries, issues);

        return new ParsedTimesheetFile(
                sourceFile,
                ImportSourceType.TEXT_FILE,
                context.year(),
                context.folderMonth(),
                context.fileNameMonth(),
                context.declaredStartDate(),
                context.declaredEndDate(),
                entries,
                calculatedTotal,
                textParseResult.declaredTotal,
                issues,
                attempts,
                rawText
        );
    }

    private ParsedTimesheetFile failedFile(
            Path sourceFile,
            TimesheetPathContext context,
            List<ValidationIssue> issues,
            List<String> attempts
    ) {
        return new ParsedTimesheetFile(
                sourceFile,
                ImportSourceType.TEXT_FILE,
                context.year(),
                context.folderMonth(),
                context.fileNameMonth(),
                context.declaredStartDate(),
                context.declaredEndDate(),
                List.of(),
                WorkDuration.zero(),
                Optional.empty(),
                issues,
                attempts,
                ""
        );
    }

    private String readText(Path sourceFile) throws IOException {
        try {
            return Files.readString(sourceFile, StandardCharsets.UTF_8);
        } catch (CharacterCodingException exception) {
            return Files.readString(sourceFile, StandardCharsets.ISO_8859_1);
        }
    }

    private TextParseResult parseText(String rawText, List<ValidationIssue> issues) {
        List<RawDayRow> rows = new ArrayList<>();
        Optional<WorkDuration> declaredTotal = Optional.empty();

        String normalized = rawText == null ? "" : rawText.replace("\uFEFF", "");
        String[] lines = normalized.split("\\R", -1);

        for (int i = 0; i < lines.length; i++) {
            int lineNumber = i + 1;
            String rawLine = lines[i];
            String trimmed = rawLine.strip();

            if (trimmed.isBlank()) {
                continue;
            }

            Matcher totalMatcher = TOTAL_LINE_PATTERN.matcher(trimmed);
            if (totalMatcher.matches()) {
                Optional<WorkDuration> parsedTotal = firstDuration(totalMatcher.group(1), lineNumber, "total", issues);
                if (parsedTotal.isPresent()) {
                    if (declaredTotal.isPresent()) {
                        issues.add(ValidationIssue.warning(
                                "DUPLICATE_TOTAL_LINE",
                                "line " + lineNumber,
                                "Multiple Total lines were found. The latest value will be used for preview, but the file should be reviewed."
                        ));
                    }
                    declaredTotal = parsedTotal;
                }
                continue;
            }

            Matcher dayMatcher = DAY_LINE_PATTERN.matcher(trimmed);
            if (dayMatcher.matches()) {
                String rawWeekday = dayMatcher.group(1).strip();
                String body = dayMatcher.group(2).strip();
                Optional<WeekdayResolver.WeekdayMatch> weekdayMatch = weekdayResolver.resolve(rawWeekday);

                if (weekdayMatch.isEmpty()) {
                    issues.add(ValidationIssue.error(
                            "INVALID_WEEKDAY",
                            "line " + lineNumber,
                            "Weekday label '" + rawWeekday + "' is not recognized."
                    ));
                    continue;
                }

                if (weekdayMatch.get().corrected()) {
                    issues.add(ValidationIssue.warning(
                            "WEEKDAY_SPELLING_CORRECTED",
                            "line " + lineNumber,
                            "Weekday label '" + rawWeekday + "' was interpreted as '" + weekdayMatch.get().normalizedLabel() + "'."
                    ));
                }

                List<WorkDuration> durations = allDurations(body, lineNumber, issues);
                if (durations.isEmpty()) {
                    issues.add(ValidationIssue.error(
                            "DURATION_NOT_FOUND",
                            "line " + lineNumber,
                            "No duration was found for " + rawWeekday + ". Expected examples: 06:10 or 06:10 > 29:40."
                    ));
                    continue;
                }

                Optional<WorkDuration> cumulative = durations.size() >= 2
                        ? Optional.of(durations.get(1))
                        : Optional.empty();

                if (durations.size() > 2) {
                    issues.add(ValidationIssue.info(
                            "EXTRA_DURATION_VALUES_IN_NOTE",
                            "line " + lineNumber,
                            "More than two duration values were found. The first value is treated as daily duration and the second as cumulative total. Later values are kept only in the raw note."
                    ));
                }

                rows.add(new RawDayRow(
                        lineNumber,
                        rawLine,
                        rawWeekday,
                        weekdayMatch.get().normalizedLabel(),
                        weekdayMatch.get().dayOfWeek(),
                        durations.get(0),
                        cumulative,
                        extractTags(body),
                        extractNotes(body)
                ));
                continue;
            }

            issues.add(ValidationIssue.info(
                    "FREEFORM_NOTE_LINE",
                    "line " + lineNumber,
                    "The line is not a day or total row and will be kept as a file note: " + abbreviate(trimmed, 120)
            ));
        }

        return new TextParseResult(rows, declaredTotal);
    }

    private Optional<WorkDuration> firstDuration(
            String rawValue,
            int lineNumber,
            String field,
            List<ValidationIssue> issues
    ) {
        Matcher matcher = DURATION_PATTERN.matcher(rawValue);
        if (!matcher.find()) {
            issues.add(ValidationIssue.error(
                    "DURATION_NOT_FOUND",
                    "line " + lineNumber,
                    "No duration could be parsed for " + field + "."
            ));
            return Optional.empty();
        }

        try {
            return Optional.of(WorkDuration.parseHoursMinutes(matcher.group(1)));
        } catch (IllegalArgumentException exception) {
            issues.add(ValidationIssue.error(
                    "INVALID_DURATION",
                    "line " + lineNumber,
                    "Invalid duration '" + matcher.group(1) + "': " + exception.getMessage()
            ));
            return Optional.empty();
        }
    }

    private List<WorkDuration> allDurations(String rawValue, int lineNumber, List<ValidationIssue> issues) {
        Matcher matcher = DURATION_PATTERN.matcher(rawValue);
        List<WorkDuration> durations = new ArrayList<>();
        while (matcher.find()) {
            try {
                durations.add(WorkDuration.parseHoursMinutes(matcher.group(1)));
            } catch (IllegalArgumentException exception) {
                issues.add(ValidationIssue.error(
                        "INVALID_DURATION",
                        "line " + lineNumber,
                        "Invalid duration '" + matcher.group(1) + "': " + exception.getMessage()
                ));
            }
        }
        return durations;
    }

    private Set<String> extractTags(String body) {
        Set<String> tags = new LinkedHashSet<>();
        Matcher matcher = PARENTHETICAL_PATTERN.matcher(body);
        while (matcher.find()) {
            String note = matcher.group(1).strip();
            String lower = note.toLowerCase();

            if (lower.contains("paid") && lower.contains("holiday")) {
                tags.add("Paid Holiday");
            } else if (lower.contains("holiday")) {
                tags.add("Holiday");
            }

            if (lower.contains("father")) {
                tags.add("Fatherhood Leave");
            }
            if (lower.contains("gift")) {
                tags.add("Gift Leave");
            }
            if (lower.contains("sick")) {
                tags.add("Sick Leave");
            }
            if (lower.contains("overtime")) {
                tags.add("Overtime");
            }
            if (lower.contains("double")) {
                tags.add("Double Pay");
            }
            if (lower.contains("manic") || lower.contains("manual")) {
                tags.add("Manual Adjustment");
            }

            if (tags.isEmpty() && !note.isBlank()) {
                tags.add(note);
            }
        }
        return tags;
    }

    private String extractNotes(String body) {
        Matcher matcher = PARENTHETICAL_PATTERN.matcher(body);
        List<String> notes = new ArrayList<>();
        while (matcher.find()) {
            String note = matcher.group(1).strip();
            if (!note.isBlank()) {
                notes.add(note);
            }
        }
        return String.join("; ", notes);
    }

    private List<AssignedDayRow> assignDates(
            TimesheetPathContext context,
            List<RawDayRow> rows,
            List<ValidationIssue> issues,
            List<String> attempts
    ) {
        if (rows.isEmpty()) {
            return List.of();
        }

        List<LocalDate> candidates = candidateStartDates(context, rows.get(0).dayOfWeek);
        if (candidates.isEmpty()) {
            issues.add(ValidationIssue.error(
                    "DATE_ASSIGNMENT_FAILED",
                    "content",
                    "Could not build any candidate dates from folder/file metadata."
            ));
            return List.of();
        }

        Assignment bestAssignment = null;
        for (LocalDate candidate : candidates) {
            Assignment assignment = evaluateCandidate(candidate, context, rows);
            if (bestAssignment == null || assignment.score < bestAssignment.score) {
                bestAssignment = assignment;
            }
        }

        if (bestAssignment == null || bestAssignment.assignedRows.isEmpty()) {
            issues.add(ValidationIssue.error(
                    "DATE_ASSIGNMENT_FAILED",
                    "content",
                    "Could not match weekday labels to real calendar dates."
            ));
            return List.of();
        }

        attempts.add("Attempt 4 - Content-driven parsing matched weekday rows starting at "
                + bestAssignment.candidateStart + " with score " + bestAssignment.score + ".");

        if (bestAssignment.score >= 1000) {
            issues.add(ValidationIssue.error(
                    "DATE_ASSIGNMENT_UNRELIABLE",
                    "content",
                    "Weekday rows could not be reliably assigned to dates. Review this file manually."
            ));
        }

        return bestAssignment.assignedRows;
    }

    private List<LocalDate> candidateStartDates(TimesheetPathContext context, DayOfWeek firstWeekday) {
        Set<LocalDate> candidates = new HashSet<>();

        if (context.declaredStartDate().isPresent()) {
            LocalDate declaredStart = context.declaredStartDate().get();
            candidates.add(declaredStart);
            for (int offset = -7; offset <= 7; offset++) {
                LocalDate candidate = declaredStart.plusDays(offset);
                if (candidate.getDayOfWeek() == firstWeekday) {
                    candidates.add(candidate);
                }
            }
        }

        if (context.year().isPresent() && context.folderMonth().isPresent()) {
            LocalDate firstOfMonth = LocalDate.of(context.year().get(), context.folderMonth().get(), 1);
            for (int offset = 0; offset <= 14; offset++) {
                LocalDate candidate = firstOfMonth.plusDays(offset);
                if (candidate.getDayOfWeek() == firstWeekday) {
                    candidates.add(candidate);
                }
            }
        }

        return candidates.stream()
                .sorted(Comparator.naturalOrder())
                .toList();
    }

    private Assignment evaluateCandidate(LocalDate candidateStart, TimesheetPathContext context, List<RawDayRow> rows) {
        List<AssignedDayRow> assignedRows = new ArrayList<>();
        int score = 0;
        LocalDate cursor = candidateStart;

        for (RawDayRow row : rows) {
            Optional<LocalDate> assignedDate = nextOrSame(cursor, row.dayOfWeek, 14);
            if (assignedDate.isEmpty()) {
                score += 1000;
                continue;
            }

            LocalDate date = assignedDate.get();
            assignedRows.add(new AssignedDayRow(date, row));
            cursor = date.plusDays(1);

            if (context.declaredStartDate().isPresent()) {
                score += (int) Math.min(30, Math.abs(ChronoUnit.DAYS.between(context.declaredStartDate().get(), candidateStart)));
            }

            if (context.declaredStartDate().isPresent() && date.isBefore(context.declaredStartDate().get())) {
                score += 20;
            }
            if (context.declaredEndDate().isPresent() && date.isAfter(context.declaredEndDate().get())) {
                score += 20;
            }

            if (context.folderMonth().isPresent() && date.getMonth() != context.folderMonth().get()) {
                boolean likelyLegitimateMonthBoundary = context.declaredEndDate().isPresent()
                        && !date.isAfter(context.declaredEndDate().get().plusDays(3));
                if (!likelyLegitimateMonthBoundary) {
                    score += 8;
                }
            }
        }

        return new Assignment(candidateStart, assignedRows, score);
    }

    private Optional<LocalDate> nextOrSame(LocalDate start, DayOfWeek target, int maxDays) {
        LocalDate candidate = start;
        for (int i = 0; i <= maxDays; i++) {
            if (candidate.getDayOfWeek() == target) {
                return Optional.of(candidate);
            }
            candidate = candidate.plusDays(1);
        }
        return Optional.empty();
    }

    private List<ImportedWorkEntry> toEntries(List<AssignedDayRow> assignedRows, List<ValidationIssue> issues) {
        List<ImportedWorkEntry> entries = new ArrayList<>();
        for (AssignedDayRow assignedRow : assignedRows) {
            RawDayRow row = assignedRow.row;
            Set<String> tags = new LinkedHashSet<>(row.tags);
            DayType dayType = inferDayType(assignedRow.workDate, row.dailyDuration, tags);

            if ((assignedRow.workDate.getDayOfWeek() == DayOfWeek.SATURDAY
                    || assignedRow.workDate.getDayOfWeek() == DayOfWeek.SUNDAY)
                    && row.dailyDuration.totalMinutes() > 0) {
                tags.add("Weekend Work");
            }

            entries.add(new ImportedWorkEntry(
                    assignedRow.workDate,
                    assignedRow.workDate.getDayOfWeek(),
                    row.rawWeekday,
                    row.normalizedWeekday,
                    row.dailyDuration,
                    row.cumulativeDuration,
                    dayType,
                    tags,
                    row.notes,
                    row.rawLine
            ));
        }
        return entries;
    }

    private DayType inferDayType(LocalDate date, WorkDuration dailyDuration, Set<String> tags) {
        if (tags.contains("Paid Holiday")) {
            return DayType.PAID_HOLIDAY;
        }
        if (tags.contains("Sick Leave")) {
            return DayType.SICK_LEAVE;
        }
        if (tags.contains("Fatherhood Leave")) {
            return DayType.FATHERHOOD_LEAVE;
        }
        if (tags.contains("Gift Leave")) {
            return DayType.GIFT_DAY_OFF;
        }
        if (tags.contains("Manual Adjustment")) {
            return DayType.MANUAL_ADJUSTMENT;
        }
        if (date.getDayOfWeek() == DayOfWeek.SATURDAY || date.getDayOfWeek() == DayOfWeek.SUNDAY) {
            return dailyDuration.totalMinutes() == 0 ? DayType.WEEKEND_OFF : DayType.WEEKEND_WORKED;
        }
        if (!tags.isEmpty()) {
            return DayType.CUSTOM_TAGGED_DAY;
        }
        return DayType.NORMAL_WORK_DAY;
    }

    private WorkDuration calculateTotal(List<ImportedWorkEntry> entries) {
        WorkDuration total = WorkDuration.zero();
        for (ImportedWorkEntry entry : entries) {
            total = total.plus(entry.dailyDuration());
        }
        return total;
    }

    private void validateDuplicateDates(List<ImportedWorkEntry> entries, List<ValidationIssue> issues) {
        Set<LocalDate> seen = new HashSet<>();
        for (ImportedWorkEntry entry : entries) {
            if (!seen.add(entry.workDate())) {
                issues.add(ValidationIssue.error(
                        "DUPLICATE_DATE_IN_FILE",
                        "content",
                        "The file contains more than one entry for " + entry.workDate() + "."
                ));
            }
        }
    }

    private void validateCumulativeTotals(List<ImportedWorkEntry> entries, List<ValidationIssue> issues) {
        WorkDuration running = WorkDuration.zero();
        for (ImportedWorkEntry entry : entries) {
            running = running.plus(entry.dailyDuration());
            if (entry.cumulativeDuration().isPresent() && !entry.cumulativeDuration().get().equals(running)) {
                issues.add(ValidationIssue.error(
                        "CUMULATIVE_TOTAL_MISMATCH",
                        entry.workDate().toString(),
                        "Cumulative total for " + entry.workDate() + " is " + entry.cumulativeDuration().get()
                                + " but calculated running total is " + running + "."
                ));
            }
        }
    }

    private void validateDeclaredTotal(
            Optional<WorkDuration> declaredTotal,
            WorkDuration calculatedTotal,
            List<ValidationIssue> issues
    ) {
        if (declaredTotal.isPresent() && !declaredTotal.get().equals(calculatedTotal)) {
            issues.add(ValidationIssue.error(
                    "DECLARED_TOTAL_MISMATCH",
                    "total",
                    "Declared total is " + declaredTotal.get() + " but calculated total is " + calculatedTotal + "."
            ));
        }
    }

    private void validateDeclaredRange(
            TimesheetPathContext context,
            List<ImportedWorkEntry> entries,
            List<ValidationIssue> issues
    ) {
        for (ImportedWorkEntry entry : entries) {
            if (context.declaredStartDate().isPresent() && entry.workDate().isBefore(context.declaredStartDate().get())) {
                issues.add(ValidationIssue.warning(
                        "ENTRY_BEFORE_DECLARED_RANGE",
                        entry.workDate().toString(),
                        "Entry " + entry.workDate() + " is before the date range declared by the file name."
                ));
            }
            if (context.declaredEndDate().isPresent() && entry.workDate().isAfter(context.declaredEndDate().get())) {
                issues.add(ValidationIssue.warning(
                        "ENTRY_AFTER_DECLARED_RANGE",
                        entry.workDate().toString(),
                        "Entry " + entry.workDate() + " is after the date range declared by the file name. This can be valid for month-boundary weeks, but it needs review."
                ));
            }
        }
    }

    private void validateMissingWeekdays(
            TimesheetPathContext context,
            List<ImportedWorkEntry> entries,
            List<ValidationIssue> issues
    ) {
        if (context.declaredStartDate().isEmpty() || context.declaredEndDate().isEmpty()) {
            return;
        }

        LocalDate start = context.declaredStartDate().get();
        LocalDate end = context.declaredEndDate().get();
        if (ChronoUnit.DAYS.between(start, end) > 10) {
            return;
        }

        Set<LocalDate> entryDates = new HashSet<>();
        for (ImportedWorkEntry entry : entries) {
            entryDates.add(entry.workDate());
        }

        LocalDate cursor = start;
        while (!cursor.isAfter(end)) {
            boolean weekday = cursor.getDayOfWeek() != DayOfWeek.SATURDAY && cursor.getDayOfWeek() != DayOfWeek.SUNDAY;
            if (weekday && !entryDates.contains(cursor)) {
                issues.add(ValidationIssue.warning(
                        "MISSING_WEEKDAY_ENTRY",
                        cursor.toString(),
                        "No entry was found for weekday " + cursor + ". If this was an off day, confirm it in the import review screen."
                ));
            }
            cursor = cursor.plusDays(1);
        }
    }

    private String abbreviate(String value, int maxLength) {
        if (value.length() <= maxLength) {
            return value;
        }
        return value.substring(0, maxLength - 3) + "...";
    }

    private record TextParseResult(List<RawDayRow> rows, Optional<WorkDuration> declaredTotal) {
    }

    private record RawDayRow(
            int lineNumber,
            String rawLine,
            String rawWeekday,
            String normalizedWeekday,
            DayOfWeek dayOfWeek,
            WorkDuration dailyDuration,
            Optional<WorkDuration> cumulativeDuration,
            Set<String> tags,
            String notes
    ) {
    }

    private record AssignedDayRow(LocalDate workDate, RawDayRow row) {
    }

    private record Assignment(LocalDate candidateStart, List<AssignedDayRow> assignedRows, int score) {
    }
}
