package com.workhour.application.usecase;

import com.workhour.application.calendar.MonthlyCalendar;
import com.workhour.application.calendar.MonthlyCalendarDay;
import com.workhour.application.calendar.MonthlyCalendarSummary;
import com.workhour.application.repository.WorkEntryRepository;
import com.workhour.application.repository.UserSettingsRepository;
import com.workhour.domain.settings.UserSettings;
import com.workhour.domain.model.DayType;
import com.workhour.domain.model.WorkEntry;
import com.workhour.domain.value.WorkDuration;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

public final class LoadMonthlyCalendarUseCase {

    private final WorkEntryRepository workEntryRepository;
    private final UserSettingsRepository userSettingsRepository;

    public LoadMonthlyCalendarUseCase(WorkEntryRepository workEntryRepository) {
        this(workEntryRepository, null);
    }

    public LoadMonthlyCalendarUseCase(WorkEntryRepository workEntryRepository, UserSettingsRepository userSettingsRepository) {
        this.workEntryRepository = Objects.requireNonNull(workEntryRepository, "workEntryRepository cannot be null");
        this.userSettingsRepository = userSettingsRepository;
    }

    public MonthlyCalendar execute(YearMonth month) {
        Objects.requireNonNull(month, "month cannot be null");

        LocalDate monthStart = month.atDay(1);
        LocalDate monthEnd = month.atEndOfMonth();
        Map<LocalDate, WorkEntry> entriesByDate = workEntryRepository.findActiveBetween(monthStart, monthEnd)
                .stream()
                .sorted(Comparator.comparing(WorkEntry::workDate))
                .collect(Collectors.toMap(
                        WorkEntry::workDate,
                        entry -> entry,
                        (first, second) -> second,
                        LinkedHashMap::new
                ));

        java.util.ArrayList<MonthlyCalendarDay> days = new java.util.ArrayList<>();
        WorkDuration total = WorkDuration.zero();
        WorkDuration weekdayTotal = WorkDuration.zero();
        WorkDuration weekendTotal = WorkDuration.zero();
        WorkDuration paidLeaveTotal = WorkDuration.zero();
        int existingCount = 0;
        int missingWeekdayCount = 0;
        int weekendWorkedCount = 0;
        int paidLeaveCount = 0;
        int warningCount = 0;

        for (int day = 1; day <= month.lengthOfMonth(); day++) {
            LocalDate date = month.atDay(day);
            WorkEntry entry = entriesByDate.get(date);
            boolean weekend = isWeekend(date);
            boolean existing = entry != null;
            DayType dayType = existing ? entry.dayType() : defaultDayTypeFor(date);
            WorkDuration duration = existing ? entry.duration() : WorkDuration.zero();
            String tags = existing ? formatTags(entry.tags()) : "";
            String notes = existing ? entry.notes() : "";
            Optional<UUID> entryId = existing ? Optional.of(entry.id()) : Optional.empty();
            boolean paidLeave = isPaidLeave(dayType);
            boolean warning = hasCalendarWarning(date, existing, dayType, duration);

            if (existing) {
                existingCount++;
                total = total.plus(duration);
                if (weekend) {
                    weekendTotal = weekendTotal.plus(duration);
                } else {
                    weekdayTotal = weekdayTotal.plus(duration);
                }
                if (paidLeave) {
                    paidLeaveTotal = paidLeaveTotal.plus(duration);
                    paidLeaveCount++;
                }
                if (dayType == DayType.WEEKEND_WORKED) {
                    weekendWorkedCount++;
                }
            } else if (!weekend) {
                missingWeekdayCount++;
            }

            if (warning) {
                warningCount++;
            }

            days.add(new MonthlyCalendarDay(
                    date,
                    date.getDayOfWeek(),
                    dayType,
                    duration,
                    tags,
                    notes,
                    entryId,
                    existing,
                    weekend,
                    paidLeave,
                    warning
            ));
        }

        ExpectedHoursCalculator expectedCalculator = new ExpectedHoursCalculator(loadSettings());
        WorkDuration expected = expectedCalculator.expectedForRange(monthStart, monthEnd);
        return new MonthlyCalendar(
                month,
                days,
                new MonthlyCalendarSummary(
                        total,
                        expected,
                        expectedCalculator.varianceLabel(total, expected),
                        weekdayTotal,
                        weekendTotal,
                        paidLeaveTotal,
                        existingCount,
                        missingWeekdayCount,
                        weekendWorkedCount,
                        paidLeaveCount,
                        warningCount
                )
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

    private DayType defaultDayTypeFor(LocalDate date) {
        return isWeekend(date) ? DayType.WEEKEND_OFF : DayType.NORMAL_WORK_DAY;
    }

    private boolean isWeekend(LocalDate date) {
        return date.getDayOfWeek() == DayOfWeek.SATURDAY || date.getDayOfWeek() == DayOfWeek.SUNDAY;
    }

    private boolean isPaidLeave(DayType dayType) {
        return dayType == DayType.PAID_HOLIDAY
                || dayType == DayType.FATHERHOOD_LEAVE
                || dayType == DayType.GIFT_DAY_OFF
                || dayType == DayType.SICK_LEAVE;
    }

    private boolean hasCalendarWarning(LocalDate date, boolean existing, DayType dayType, WorkDuration duration) {
        if (!existing) {
            return !isWeekend(date);
        }
        if (isWeekend(date) && duration.totalMinutes() > 0 && dayType != DayType.WEEKEND_WORKED && dayType != DayType.EXCEPTION_DAY) {
            return true;
        }
        if (!isWeekend(date) && dayType == DayType.NORMAL_WORK_DAY && duration.totalMinutes() == 0) {
            return true;
        }
        if (isPaidLeave(dayType) && duration.totalMinutes() == 0) {
            return true;
        }
        return false;
    }

    private String formatTags(Set<String> tags) {
        if (tags == null || tags.isEmpty()) {
            return "";
        }
        return tags.stream().sorted(String.CASE_INSENSITIVE_ORDER).collect(Collectors.joining(", "));
    }
}
