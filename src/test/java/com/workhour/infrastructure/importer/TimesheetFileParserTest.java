package com.workhour.infrastructure.importer;

import com.workhour.domain.importing.ImportFileStatus;
import com.workhour.domain.importing.ParsedTimesheetFile;
import com.workhour.domain.validation.IssueSeverity;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TimesheetFileParserTest {

    @TempDir
    Path tempDir;

    private final TimesheetFileParser parser = new TimesheetFileParser();

    @Test
    void parsesExistingCumulativeWeeklyFormatAndCorrectsTuesady() throws Exception {
        Path root = tempDir.resolve("Hours");
        Path folder = root.resolve("2026").resolve("6. June");
        Files.createDirectories(folder);
        Path file = folder.resolve("15 - 19.txt");
        Files.writeString(file, """
                Monday   : 06:00 > 06:00
                Tuesady  : 05:10 > 11:10
                Wednesday: 06:00 > 17:10
                Thursday : 06:20 > 23:30
                Friday   : 06:10 > 29:40
                Total    : 29:40
                """);

        ParsedTimesheetFile parsed = parser.parse(root, file);

        assertEquals(ImportFileStatus.WARNING, parsed.status());
        assertEquals(5, parsed.entries().size());
        assertEquals(LocalDate.of(2026, 6, 15), parsed.entries().get(0).workDate());
        assertEquals(LocalDate.of(2026, 6, 16), parsed.entries().get(1).workDate());
        assertEquals("Tuesday", parsed.entries().get(1).normalizedWeekdayLabel());
        assertEquals("29:40", parsed.calculatedTotal().toDisplayText());
        assertTrue(parsed.issues().stream().anyMatch(issue -> "WEEKDAY_SPELLING_CORRECTED".equals(issue.code())));
        assertTrue(parsed.issues().stream().noneMatch(issue -> issue.severity() == IssueSeverity.ERROR));
    }

    @Test
    void marksWrongDeclaredTotalAsNeedsReview() throws Exception {
        Path root = tempDir.resolve("Hours");
        Path folder = root.resolve("2026").resolve("6. June");
        Files.createDirectories(folder);
        Path file = folder.resolve("29 - 30.txt");
        Files.writeString(file, """
                Monday   : 07:10 > 07:10
                Tuesady  : 05:50 > 13:00
                Total    : 44:10
                """);

        ParsedTimesheetFile parsed = parser.parse(root, file);

        assertEquals(ImportFileStatus.NEEDS_REVIEW, parsed.status());
        assertEquals("13:00", parsed.calculatedTotal().toDisplayText());
        assertTrue(parsed.issues().stream().anyMatch(issue -> "DECLARED_TOTAL_MISMATCH".equals(issue.code())));
    }

    @Test
    void assignsPreviousMondayWhenFileNameRangeStartsTuesdayButContentIncludesMonday() throws Exception {
        Path root = tempDir.resolve("Hours");
        Path folder = root.resolve("2026").resolve("4. April");
        Files.createDirectories(folder);
        Path file = folder.resolve("7 - 10.txt");
        Files.writeString(file, """
                Monday   : 00:00 > 00:00
                Tuesady  : 05:30 > 05:30
                Wednesday: 06:30 > 12:00
                Thursday : 06:50 > 18:50
                Friday   : 05:40 > 24:30
                Total    : 24:30
                """);

        ParsedTimesheetFile parsed = parser.parse(root, file);

        assertEquals(LocalDate.of(2026, 4, 6), parsed.entries().get(0).workDate());
        assertEquals(LocalDate.of(2026, 4, 10), parsed.entries().get(4).workDate());
        assertEquals("24:30", parsed.calculatedTotal().toDisplayText());
        assertTrue(parsed.issues().stream().anyMatch(issue -> "ENTRY_BEFORE_DECLARED_RANGE".equals(issue.code())));
    }
}
