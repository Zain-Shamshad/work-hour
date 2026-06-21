package com.workhour.infrastructure.importer;

import com.workhour.domain.validation.ValidationIssue;

import java.nio.file.Path;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.Month;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class TimesheetPathParser {

    private static final Pattern YEAR_PATTERN = Pattern.compile("^(19|20)\\d{2}$");
    private static final Pattern ANY_YEAR_PATTERN = Pattern.compile("(19|20)\\d{2}");
    private static final Pattern MONTH_FOLDER_PATTERN = Pattern.compile("^\\s*(\\d{1,2})\\s*\\.\\s*([A-Za-z]+)\\s*$");
    private static final Pattern INTEGER_PATTERN = Pattern.compile("\\d+");

    private final MonthNameResolver monthNameResolver = new MonthNameResolver();

    TimesheetPathContext parse(Path rootFolder, Path sourceFile) {
        List<ValidationIssue> issues = new ArrayList<>();
        List<String> attempts = new ArrayList<>();

        Path relativePath = toRelative(rootFolder, sourceFile);
        List<String> parts = toParts(relativePath);
        String fileName = sourceFile.getFileName().toString();
        String monthFolderName = sourceFile.getParent() == null ? "" : sourceFile.getParent().getFileName().toString();

        Optional<Integer> year = parseStrictYear(parts, attempts, issues);
        if (year.isEmpty()) {
            year = parseFlexibleYear(parts, attempts, issues);
        }

        Optional<Month> folderMonth = parseMonthFolder(monthFolderName, attempts, issues);
        Optional<Month> fileNameMonth = monthNameResolver.firstMonthNameIn(fileName);
        if (fileNameMonth.isPresent() && folderMonth.isPresent() && fileNameMonth.get() != folderMonth.get()) {
            issues.add(ValidationIssue.warning(
                    "FILE_MONTH_DIFFERS_FROM_FOLDER",
                    "fileName",
                    "File name mentions " + fileNameMonth.get() + " but folder is " + folderMonth.get() + ". Folder month will be used as primary metadata."
            ));
        }

        List<Integer> integersInFileName = firstIntegers(fileName, 2);
        Optional<Integer> startDay = integersInFileName.isEmpty()
                ? Optional.empty()
                : Optional.of(integersInFileName.get(0));
        Optional<Integer> endDay = integersInFileName.size() >= 2
                ? Optional.of(integersInFileName.get(1))
                : startDay;

        if (startDay.isPresent()) {
            attempts.add("Attempt 2 - Flexible numeric extraction found start day " + startDay.get()
                    + endDay.map(value -> " and end day " + value).orElse(""));
        } else {
            attempts.add("Attempt 2 - Flexible numeric extraction could not find day numbers in file name.");
            issues.add(ValidationIssue.warning(
                    "WEEK_RANGE_NOT_FOUND",
                    "fileName",
                    "No start/end day could be extracted from the file name. Content-driven parsing will be attempted."
            ));
        }

        DateRange dateRange = buildDateRange(year, folderMonth, startDay, endDay, fileNameMonth, issues, attempts);

        return new TimesheetPathContext(
                year,
                folderMonth,
                fileNameMonth,
                startDay,
                endDay,
                dateRange.startDate,
                dateRange.endDate,
                List.copyOf(issues),
                List.copyOf(attempts)
        );
    }

    private Path toRelative(Path rootFolder, Path sourceFile) {
        if (rootFolder == null) {
            return sourceFile;
        }

        try {
            return rootFolder.toAbsolutePath().normalize().relativize(sourceFile.toAbsolutePath().normalize());
        } catch (IllegalArgumentException exception) {
            return sourceFile;
        }
    }

    private List<String> toParts(Path path) {
        List<String> parts = new ArrayList<>();
        for (Path part : path) {
            parts.add(part.toString());
        }
        return parts;
    }

    private Optional<Integer> parseStrictYear(List<String> parts, List<String> attempts, List<ValidationIssue> issues) {
        for (String part : parts) {
            if (YEAR_PATTERN.matcher(part).matches()) {
                attempts.add("Attempt 1 - Strict expected pattern found year folder " + part + ".");
                return Optional.of(Integer.parseInt(part));
            }
        }

        attempts.add("Attempt 1 - Strict expected pattern did not find a yyyy year folder.");
        issues.add(ValidationIssue.warning(
                "STRICT_YEAR_NOT_FOUND",
                "path",
                "No strict yyyy year folder was found. Flexible year extraction will be used."
        ));
        return Optional.empty();
    }

    private Optional<Integer> parseFlexibleYear(List<String> parts, List<String> attempts, List<ValidationIssue> issues) {
        for (String part : parts) {
            Matcher matcher = ANY_YEAR_PATTERN.matcher(part);
            if (matcher.find()) {
                attempts.add("Attempt 2 - Flexible numeric extraction found year " + matcher.group() + ".");
                return Optional.of(Integer.parseInt(matcher.group()));
            }
        }

        attempts.add("Attempt 2 - Flexible numeric extraction could not find a valid year.");
        issues.add(ValidationIssue.error(
                "YEAR_NOT_FOUND",
                "path",
                "A valid year could not be inferred from the folder path."
        ));
        return Optional.empty();
    }

    private Optional<Month> parseMonthFolder(String monthFolderName, List<String> attempts, List<ValidationIssue> issues) {
        Matcher strictMatcher = MONTH_FOLDER_PATTERN.matcher(monthFolderName);
        if (strictMatcher.matches()) {
            int prefix = Integer.parseInt(strictMatcher.group(1));
            Optional<Month> byName = monthNameResolver.firstMonthNameIn(strictMatcher.group(2));
            if (byName.isPresent()) {
                attempts.add("Attempt 1 - Strict expected pattern found month folder " + monthFolderName + ".");
                if (prefix != byName.get().getValue()) {
                    issues.add(ValidationIssue.info(
                            "MONTH_PREFIX_DIFFERS_FROM_NAME",
                            "monthFolder",
                            "Month folder prefix " + prefix + " does not match " + byName.get()
                                    + ". The month name will be trusted because your existing data uses sequence-like prefixes in some folders."
                    ));
                }
                return byName;
            }
        }

        Optional<Month> byName = monthNameResolver.firstMonthNameIn(monthFolderName);
        if (byName.isPresent()) {
            attempts.add("Attempt 2 - Flexible month extraction found month name " + byName.get() + ".");
            return byName;
        }

        List<Integer> numbers = firstIntegers(monthFolderName, 1);
        if (!numbers.isEmpty() && numbers.get(0) >= 1 && numbers.get(0) <= 12) {
            Month month = Month.of(numbers.get(0));
            attempts.add("Attempt 2 - Flexible month extraction used numeric month " + month + ".");
            return Optional.of(month);
        }

        attempts.add("Attempt 2 - Flexible month extraction could not find a valid month.");
        issues.add(ValidationIssue.error(
                "MONTH_NOT_FOUND",
                "monthFolder",
                "A valid month could not be inferred from folder: " + monthFolderName
        ));
        return Optional.empty();
    }

    private List<Integer> firstIntegers(String rawValue, int maxCount) {
        Matcher matcher = INTEGER_PATTERN.matcher(rawValue);
        List<Integer> values = new ArrayList<>();
        while (matcher.find() && values.size() < maxCount) {
            values.add(Integer.parseInt(matcher.group()));
        }
        return values;
    }

    private DateRange buildDateRange(
            Optional<Integer> year,
            Optional<Month> folderMonth,
            Optional<Integer> startDay,
            Optional<Integer> endDay,
            Optional<Month> fileNameMonth,
            List<ValidationIssue> issues,
            List<String> attempts
    ) {
        if (year.isEmpty() || folderMonth.isEmpty() || startDay.isEmpty()) {
            attempts.add("Attempt 3 - Date reconstruction skipped because year/month/start day metadata is incomplete.");
            return new DateRange(Optional.empty(), Optional.empty());
        }

        try {
            LocalDate startDate = LocalDate.of(year.get(), folderMonth.get(), startDay.get());
            Optional<LocalDate> endDate = Optional.empty();

            if (endDay.isPresent()) {
                Month endMonth = folderMonth.get();
                int endYear = year.get();
                if (endDay.get() < startDay.get()) {
                    LocalDate firstNextMonth = LocalDate.of(year.get(), folderMonth.get(), 1).plusMonths(1);
                    endMonth = firstNextMonth.getMonth();
                    endYear = firstNextMonth.getYear();
                } else if (fileNameMonth.isPresent()
                        && fileNameMonth.get() != folderMonth.get()
                        && endDay.get() <= 7
                        && startDay.get() >= 24) {
                    LocalDate firstNextMonth = LocalDate.of(year.get(), folderMonth.get(), 1).plusMonths(1);
                    endMonth = firstNextMonth.getMonth();
                    endYear = firstNextMonth.getYear();
                }

                endDate = Optional.of(LocalDate.of(endYear, endMonth, endDay.get()));
            }

            attempts.add("Attempt 3 - Date reconstruction built declared range "
                    + startDate + endDate.map(value -> " to " + value).orElse("") + ".");
            return new DateRange(Optional.of(startDate), endDate);
        } catch (DateTimeException exception) {
            attempts.add("Attempt 3 - Date reconstruction failed: " + exception.getMessage());
            issues.add(ValidationIssue.error(
                    "DECLARED_DATE_INVALID",
                    "fileName",
                    "The file name/folder date is not a valid calendar date: " + exception.getMessage()
            ));
            return new DateRange(Optional.empty(), Optional.empty());
        }
    }

    private record DateRange(Optional<LocalDate> startDate, Optional<LocalDate> endDate) {
    }
}
