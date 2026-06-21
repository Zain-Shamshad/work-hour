package com.workhour.domain.importing;

import com.workhour.domain.model.DayType;
import com.workhour.domain.value.WorkDuration;
import org.junit.jupiter.api.Test;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ImportEntryCorrectionCommandTest {

    @Test
    void derivesDayOfWeekAndNormalizedLabelFromCorrectedDate() {
        ImportEntryCorrectionCommand command = new ImportEntryCorrectionCommand(
                UUID.randomUUID(),
                LocalDate.of(2026, 6, 15),
                DayType.NORMAL_WORK_DAY,
                WorkDuration.parseHoursMinutes("05:10"),
                Optional.of(WorkDuration.parseHoursMinutes("11:10")),
                "Overtime",
                "Corrected manually",
                "Monday : 05:10 > 11:10"
        );

        assertEquals(DayOfWeek.MONDAY, command.dayOfWeek());
        assertEquals("Monday", command.normalizedWeekdayLabel());
    }
}
