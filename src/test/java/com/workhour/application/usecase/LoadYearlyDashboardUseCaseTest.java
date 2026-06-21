package com.workhour.application.usecase;

import com.workhour.domain.model.DayType;
import com.workhour.domain.model.WorkEntry;
import com.workhour.domain.value.WorkDuration;
import com.workhour.infrastructure.repository.InMemoryWorkEntryRepository;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.Year;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LoadYearlyDashboardUseCaseTest {

    @Test
    void buildsYearlyDashboardFromApprovedEntries() {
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
                LocalDate.of(2026, 7, 1),
                DayType.PAID_HOLIDAY,
                WorkDuration.parseHoursMinutes("8:00"),
                Set.of("Paid Holiday"),
                "Paid holiday",
                ""
        ));
        repository.save(new WorkEntry(
                UUID.randomUUID(),
                LocalDate.of(2026, 8, 10),
                DayType.UNPAID_HOLIDAY,
                WorkDuration.parseHoursMinutes("3:00"),
                Set.of("Unpaid Holiday"),
                "Unpaid adjustment",
                ""
        ));

        var dashboard = new LoadYearlyDashboardUseCase(repository).execute(Year.of(2026));

        assertEquals(12, dashboard.months().size());
        assertEquals("22:30", dashboard.summary().totalDuration().toDisplayText());
        assertEquals("19:30", dashboard.summary().paidDuration().toDisplayText());
        assertEquals("3:00", dashboard.summary().unpaidDuration().toDisplayText());
        assertEquals(4, dashboard.summary().entryCount());
        assertEquals(1, dashboard.summary().weekendWorkedCount());
        assertEquals(2, dashboard.summary().holidayCount());
        assertTrue(dashboard.summary().missingWeekdayCount() > 0);
        assertTrue(dashboard.summary().highestMonth().isPresent());
        assertEquals(7, dashboard.summary().highestMonth().get().getMonthValue());
    }
}
