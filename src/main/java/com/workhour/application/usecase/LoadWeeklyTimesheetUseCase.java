package com.workhour.application.usecase;

import com.workhour.application.repository.WorkEntryRepository;
import com.workhour.application.repository.UserSettingsRepository;
import com.workhour.domain.settings.UserSettings;
import com.workhour.application.timesheet.WeeklyTimesheet;
import com.workhour.application.timesheet.WeeklyTimesheetRow;
import com.workhour.application.timesheet.WeeklyTimesheetSummary;
import com.workhour.domain.model.DayType;
import com.workhour.domain.model.WorkEntry;
import com.workhour.domain.value.WorkDuration;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

public final class LoadWeeklyTimesheetUseCase {

    private final WorkEntryRepository workEntryRepository;
    private final UserSettingsRepository userSettingsRepository;

    public LoadWeeklyTimesheetUseCase(WorkEntryRepository workEntryRepository) {
        this(workEntryRepository, null);
    }

    public LoadWeeklyTimesheetUseCase(WorkEntryRepository workEntryRepository, UserSettingsRepository userSettingsRepository) {
        this.workEntryRepository = Objects.requireNonNull(workEntryRepository, "workEntryRepository cannot be null");
        this.userSettingsRepository = userSettingsRepository;
    }

    public WeeklyTimesheet execute(LocalDate anyDateInWeek) {
        Objects.requireNonNull(anyDateInWeek, "anyDateInWeek cannot be null");

        LocalDate weekStart = anyDateInWeek.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        LocalDate weekEnd = weekStart.plusDays(6);

        Map<LocalDate, WorkEntry> entriesByDate = workEntryRepository.findActiveBetween(weekStart, weekEnd)
                .stream()
                .sorted(Comparator.comparing(WorkEntry::workDate))
                .collect(Collectors.toMap(WorkEntry::workDate, Function.identity(), (first, second) -> second));

        List<WeeklyTimesheetRow> rows = new ArrayList<>();
        WorkDuration total = WorkDuration.zero();
        int existingCount = 0;
        int weekendWorkedCount = 0;
        int paidLeaveCount = 0;

        for (int offset = 0; offset < 7; offset++) {
            LocalDate date = weekStart.plusDays(offset);
            WorkEntry entry = entriesByDate.get(date);

            if (entry == null) {
                DayType defaultDayType = isWeekend(date) ? DayType.WEEKEND_OFF : DayType.NORMAL_WORK_DAY;
                rows.add(new WeeklyTimesheetRow(
                        Optional.empty(),
                        date.getDayOfWeek(),
                        date,
                        defaultDayType,
                        WorkDuration.zero(),
                        "",
                        "",
                        false
                ));
                continue;
            }

            total = total.plus(entry.duration());
            existingCount++;
            if (entry.dayType() == DayType.WEEKEND_WORKED) {
                weekendWorkedCount++;
            }
            if (entry.dayType() == DayType.PAID_HOLIDAY
                    || entry.dayType() == DayType.FATHERHOOD_LEAVE
                    || entry.dayType() == DayType.GIFT_DAY_OFF) {
                paidLeaveCount++;
            }

            rows.add(new WeeklyTimesheetRow(
                    Optional.of(entry.id()),
                    date.getDayOfWeek(),
                    date,
                    entry.dayType(),
                    entry.duration(),
                    formatTags(entry.tags()),
                    entry.notes(),
                    true
            ));
        }

        ExpectedHoursCalculator expectedCalculator = new ExpectedHoursCalculator(loadSettings());
        WorkDuration expected = expectedCalculator.expectedForRange(weekStart, weekEnd);
        return new WeeklyTimesheet(
                weekStart,
                weekEnd,
                rows,
                new WeeklyTimesheetSummary(total, expected, expectedCalculator.varianceLabel(total, expected), existingCount, weekendWorkedCount, paidLeaveCount)
        );
    }

    private UserSettings loadSettings() {
        if (userSettingsRepository == null) {
            return UserSettings.defaults();
        }
        try {
            return userSettingsRepository.load();
        } catch (Exception ignored) {
            return UserSettings.defaults();
        }
    }

    private boolean isWeekend(LocalDate date) {
        return date.getDayOfWeek() == DayOfWeek.SATURDAY || date.getDayOfWeek() == DayOfWeek.SUNDAY;
    }

    private String formatTags(Set<String> tags) {
        if (tags == null || tags.isEmpty()) {
            return "";
        }
        return tags.stream().sorted(String.CASE_INSENSITIVE_ORDER).collect(Collectors.joining(", "));
    }
}
