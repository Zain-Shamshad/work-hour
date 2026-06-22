package com.workhour.application.yearly;

import com.workhour.domain.value.WorkDuration;

import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.Objects;

public record YearlyMonthSummary(
        YearMonth month,
        WorkDuration totalHoursWorked,
        WorkDuration totalHoursExpected,
        String hoursVarianceLabel,
        WorkDuration paidDuration,
        WorkDuration unpaidDuration,
        WorkDuration weekdayDuration,
        WorkDuration weekendDuration,
        int entryCount,
        int missingWeekdayCount,
        int holidayCount,
        int weekendWorkedCount,
        int specialLeaveCount,
        int warningCount
) {

    private static final DateTimeFormatter MONTH_FORMATTER = DateTimeFormatter.ofPattern("MMM yyyy");

    public YearlyMonthSummary {
        Objects.requireNonNull(month, "month cannot be null");
        Objects.requireNonNull(totalHoursWorked, "totalHoursWorked cannot be null");
        Objects.requireNonNull(totalHoursExpected, "totalHoursExpected cannot be null");
        Objects.requireNonNull(paidDuration, "paidDuration cannot be null");
        Objects.requireNonNull(unpaidDuration, "unpaidDuration cannot be null");
        Objects.requireNonNull(weekdayDuration, "weekdayDuration cannot be null");
        Objects.requireNonNull(weekendDuration, "weekendDuration cannot be null");
        hoursVarianceLabel = hoursVarianceLabel == null || hoursVarianceLabel.isBlank() ? "On target 0:00" : hoursVarianceLabel;
        if (entryCount < 0 || missingWeekdayCount < 0 || holidayCount < 0 || weekendWorkedCount < 0 || specialLeaveCount < 0 || warningCount < 0) {
            throw new IllegalArgumentException("Yearly month summary counts cannot be negative.");
        }
    }

    public YearlyMonthSummary(
            YearMonth month,
            WorkDuration totalDuration,
            WorkDuration paidDuration,
            WorkDuration unpaidDuration,
            WorkDuration weekdayDuration,
            WorkDuration weekendDuration,
            int entryCount,
            int missingWeekdayCount,
            int holidayCount,
            int weekendWorkedCount,
            int specialLeaveCount,
            int warningCount
    ) {
        this(month, totalDuration, WorkDuration.zero(), "On target 0:00", paidDuration, unpaidDuration, weekdayDuration, weekendDuration,
                entryCount, missingWeekdayCount, holidayCount, weekendWorkedCount, specialLeaveCount, warningCount);
    }

    public WorkDuration totalDuration() {
        return totalHoursWorked;
    }

    public String monthLabel() {
        return month.format(MONTH_FORMATTER);
    }

    public String reviewStatus() {
        if (warningCount == 0) {
            return "Clean";
        }
        return warningCount + " warning" + (warningCount == 1 ? "" : "s");
    }
}
