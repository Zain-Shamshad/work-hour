package com.workhour.application.usecase;

import com.workhour.domain.model.DayType;
import com.workhour.domain.model.WorkEntry;
import com.workhour.domain.value.WorkDuration;
import com.workhour.infrastructure.repository.InMemoryWorkEntryRepository;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LoadMonthlyCalendarUseCaseTest {

    @Test
    void buildsMonthlyCalendarSummaryFromApprovedEntries() {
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
        repository.save(new WorkEntry(
                UUID.randomUUID(),
                LocalDate.of(2026, 6, 20),
                DayType.WEEKEND_WORKED,
                WorkDuration.parseHoursMinutes("5:30"),
                Set.of("Weekend Work"),
                "Approved weekend work",
                "Saturday : 05:30 > 05:30"
        ));
        repository.save(new WorkEntry(
                UUID.randomUUID(),
                LocalDate.of(2026, 6, 22),
                DayType.PAID_HOLIDAY,
                WorkDuration.parseHoursMinutes("8:00"),
                Set.of("Paid Holiday"),
                "Paid holiday",
                ""
        ));

        var calendar = new LoadMonthlyCalendarUseCase(repository).execute(YearMonth.of(2026, 6));

        assertEquals(30, calendar.days().size());
        assertEquals("19:30", calendar.summary().totalDuration().toDisplayText());
        assertEquals("14:00", calendar.summary().weekdayDuration().toDisplayText());
        assertEquals("5:30", calendar.summary().weekendDuration().toDisplayText());
        assertEquals("8:00", calendar.summary().paidLeaveDuration().toDisplayText());
        assertEquals(1, calendar.summary().weekendWorkedCount());
        assertEquals(1, calendar.summary().paidLeaveCount());
        assertTrue(calendar.summary().missingWeekdayCount() > 0);
    }
}
