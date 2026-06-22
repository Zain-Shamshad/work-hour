package com.workhour.application.usecase;

import com.workhour.application.repository.WorkEntryRepository;
import com.workhour.application.repository.UserSettingsRepository;
import com.workhour.domain.settings.UserSettings;
import com.workhour.application.yearly.YearlyDashboard;
import com.workhour.application.yearly.YearlyDashboardSummary;
import com.workhour.application.yearly.YearlyMonthSummary;
import com.workhour.domain.model.DayType;
import com.workhour.domain.model.WorkEntry;
import com.workhour.domain.value.WorkDuration;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.Year;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;

public final class LoadYearlyDashboardUseCase {

    private final WorkEntryRepository workEntryRepository;
    private final UserSettingsRepository userSettingsRepository;

    public LoadYearlyDashboardUseCase(WorkEntryRepository workEntryRepository) {
        this(workEntryRepository, null);
    }

    public LoadYearlyDashboardUseCase(WorkEntryRepository workEntryRepository, UserSettingsRepository userSettingsRepository) {
        this.workEntryRepository = Objects.requireNonNull(workEntryRepository, "workEntryRepository cannot be null");
        this.userSettingsRepository = userSettingsRepository;
    }

    public YearlyDashboard execute(Year year) {
        Objects.requireNonNull(year, "year cannot be null");

        LocalDate startDate = year.atDay(1);
        LocalDate endDate = year.atMonth(12).atEndOfMonth();
        Map<LocalDate, WorkEntry> entriesByDate = workEntryRepository.findActiveBetween(startDate, endDate)
                .stream()
                .sorted(Comparator.comparing(WorkEntry::workDate))
                .collect(Collectors.toMap(
                        WorkEntry::workDate,
                        entry -> entry,
                        (first, second) -> second,
                        LinkedHashMap::new
                ));

        List<YearlyMonthSummary> months = new ArrayList<>();
        for (int month = 1; month <= 12; month++) {
            months.add(buildMonthSummary(YearMonth.of(year.getValue(), month), entriesByDate));
        }

        return new YearlyDashboard(year, months, buildSummary(months));
    }

    public YearlyDashboard execute(int year) {
        return execute(Year.of(year));
    }

    private YearlyMonthSummary buildMonthSummary(YearMonth month, Map<LocalDate, WorkEntry> entriesByDate) {
        WorkDuration total = WorkDuration.zero();
        WorkDuration paid = WorkDuration.zero();
        WorkDuration unpaid = WorkDuration.zero();
        WorkDuration weekday = WorkDuration.zero();
        WorkDuration weekend = WorkDuration.zero();
        int entryCount = 0;
        int missingWeekdayCount = 0;
        int holidayCount = 0;
        int weekendWorkedCount = 0;
        int specialLeaveCount = 0;
        int warningCount = 0;

        for (int day = 1; day <= month.lengthOfMonth(); day++) {
            LocalDate date = month.atDay(day);
            WorkEntry entry = entriesByDate.get(date);
            boolean weekendDate = isWeekend(date);

            if (entry == null) {
                if (!weekendDate) {
                    missingWeekdayCount++;
                    warningCount++;
                }
                continue;
            }

            entryCount++;
            WorkDuration duration = entry.duration();
            DayType dayType = entry.dayType();
            total = total.plus(duration);

            if (isPaid(dayType)) {
                paid = paid.plus(duration);
            }
            if (isUnpaid(dayType)) {
                unpaid = unpaid.plus(duration);
            }
            if (weekendDate) {
                weekend = weekend.plus(duration);
            } else {
                weekday = weekday.plus(duration);
            }
            if (isHoliday(dayType)) {
                holidayCount++;
            }
            if (dayType == DayType.WEEKEND_WORKED) {
                weekendWorkedCount++;
            }
            if (isSpecialLeave(dayType)) {
                specialLeaveCount++;
            }
            if (hasWarning(date, dayType, duration)) {
                warningCount++;
            }
        }

        ExpectedHoursCalculator expectedCalculator = new ExpectedHoursCalculator(loadSettings());
        WorkDuration expected = expectedCalculator.expectedForRange(month.atDay(1), month.atEndOfMonth());
        return new YearlyMonthSummary(
                month,
                total,
                expected,
                expectedCalculator.varianceLabel(total, expected),
                paid,
                unpaid,
                weekday,
                weekend,
                entryCount,
                missingWeekdayCount,
                holidayCount,
                weekendWorkedCount,
                specialLeaveCount,
                warningCount
        );
    }

    private YearlyDashboardSummary buildSummary(List<YearlyMonthSummary> months) {
        WorkDuration total = WorkDuration.zero();
        WorkDuration paid = WorkDuration.zero();
        WorkDuration unpaid = WorkDuration.zero();
        int entryCount = 0;
        int missingWeekdayCount = 0;
        int holidayCount = 0;
        int weekendWorkedCount = 0;
        int specialLeaveCount = 0;
        int warningCount = 0;

        for (YearlyMonthSummary month : months) {
            total = total.plus(month.totalDuration());
            paid = paid.plus(month.paidDuration());
            unpaid = unpaid.plus(month.unpaidDuration());
            entryCount += month.entryCount();
            missingWeekdayCount += month.missingWeekdayCount();
            holidayCount += month.holidayCount();
            weekendWorkedCount += month.weekendWorkedCount();
            specialLeaveCount += month.specialLeaveCount();
            warningCount += month.warningCount();
        }

        Optional<YearMonth> highestMonth = months.stream()
                .filter(month -> month.totalDuration().totalMinutes() > 0)
                .max(Comparator.comparingInt(month -> month.totalDuration().totalMinutes()))
                .map(YearlyMonthSummary::month);

        Optional<YearMonth> lowestMonth = months.stream()
                .filter(month -> month.totalDuration().totalMinutes() > 0)
                .min(Comparator.comparingInt(month -> month.totalDuration().totalMinutes()))
                .map(YearlyMonthSummary::month);

        WorkDuration averageWeeklyDuration = WorkDuration.ofMinutes((total.totalMinutes() + 26) / 52);
        WorkDuration expected = WorkDuration.zero();
        for (YearlyMonthSummary month : months) {
            expected = expected.plus(month.totalHoursExpected());
        }
        ExpectedHoursCalculator expectedCalculator = new ExpectedHoursCalculator(loadSettings());

        return new YearlyDashboardSummary(
                total,
                expected,
                expectedCalculator.varianceLabel(total, expected),
                paid,
                unpaid,
                averageWeeklyDuration,
                highestMonth,
                lowestMonth,
                entryCount,
                missingWeekdayCount,
                holidayCount,
                weekendWorkedCount,
                specialLeaveCount,
                warningCount
        );
    }

    private UserSettings loadSettings() {
        if (userSettingsRepository == null) {
            return UserSettings.defaults();
        }
        try {
            return userSettingsRepository.load();
        } catch (RuntimeException exception) {
            return UserSettings.defaults();
        }
    }

    private boolean isWeekend(LocalDate date) {
        return date.getDayOfWeek() == DayOfWeek.SATURDAY || date.getDayOfWeek() == DayOfWeek.SUNDAY;
    }

    private boolean isPaid(DayType dayType) {
        return dayType != DayType.UNPAID_HOLIDAY && dayType != DayType.WEEKEND_OFF;
    }

    private boolean isUnpaid(DayType dayType) {
        return dayType == DayType.UNPAID_HOLIDAY;
    }

    private boolean isHoliday(DayType dayType) {
        return dayType == DayType.PAID_HOLIDAY || dayType == DayType.UNPAID_HOLIDAY;
    }

    private boolean isSpecialLeave(DayType dayType) {
        return dayType == DayType.FATHERHOOD_LEAVE
                || dayType == DayType.GIFT_DAY_OFF
                || dayType == DayType.SICK_LEAVE;
    }

    private boolean hasWarning(LocalDate date, DayType dayType, WorkDuration duration) {
        if (isWeekend(date) && duration.totalMinutes() > 0 && dayType != DayType.WEEKEND_WORKED && dayType != DayType.EXCEPTION_DAY) {
            return true;
        }
        if (!isWeekend(date) && dayType == DayType.NORMAL_WORK_DAY && duration.totalMinutes() == 0) {
            return true;
        }
        if (isSpecialLeave(dayType) && duration.totalMinutes() == 0) {
            return true;
        }
        if (dayType == DayType.PAID_HOLIDAY && duration.totalMinutes() == 0) {
            return true;
        }
        return false;
    }
}
