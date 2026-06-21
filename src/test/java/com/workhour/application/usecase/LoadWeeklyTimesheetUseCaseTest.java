package com.workhour.application.usecase;

import com.workhour.domain.model.DayType;
import com.workhour.domain.model.WorkEntry;
import com.workhour.domain.value.WorkDuration;
import com.workhour.infrastructure.repository.InMemoryWorkEntryRepository;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

class LoadWeeklyTimesheetUseCaseTest {

    @Test
    void loadsMondayToSundayWeekWithImportedEntry() {
        InMemoryWorkEntryRepository repository = new InMemoryWorkEntryRepository();
        repository.save(new WorkEntry(
                UUID.randomUUID(),
                LocalDate.of(2026, 6, 15),
                DayType.NORMAL_WORK_DAY,
                WorkDuration.parseHoursMinutes("6:00"),
                Set.of("Imported"),
                "",
                "Monday : 06:00 > 06:00"
        ));

        var result = new LoadWeeklyTimesheetUseCase(repository).execute(LocalDate.of(2026, 6, 17));

        assertEquals(LocalDate.of(2026, 6, 15), result.weekStart());
        assertEquals(LocalDate.of(2026, 6, 21), result.weekEnd());
        assertEquals(7, result.rows().size());
        assertEquals("6:00", result.summary().totalDuration().toDisplayText());
        assertEquals(1, result.summary().existingEntryCount());
        assertEquals(DayType.WEEKEND_OFF, result.rows().get(5).dayType());
    }
}
