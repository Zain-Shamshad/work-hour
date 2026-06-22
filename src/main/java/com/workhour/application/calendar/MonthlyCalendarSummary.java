package com.workhour.application.calendar;

import com.workhour.domain.value.WorkDuration;

import java.util.Objects;

public record MonthlyCalendarSummary(
        WorkDuration totalHoursWorked,
        WorkDuration totalHoursExpected,
        String hoursVarianceLabel,
        WorkDuration weekdayDuration,
        WorkDuration weekendDuration,
        WorkDuration paidLeaveDuration,
        int existingEntryCount,
        int missingWeekdayCount,
        int weekendWorkedCount,
        int paidLeaveCount,
        int warningCount
) {
    public MonthlyCalendarSummary {
        Objects.requireNonNull(totalHoursWorked, "totalHoursWorked cannot be null");
        Objects.requireNonNull(totalHoursExpected, "totalHoursExpected cannot be null");
        Objects.requireNonNull(weekdayDuration, "weekdayDuration cannot be null");
        Objects.requireNonNull(weekendDuration, "weekendDuration cannot be null");
        Objects.requireNonNull(paidLeaveDuration, "paidLeaveDuration cannot be null");
        hoursVarianceLabel = hoursVarianceLabel == null || hoursVarianceLabel.isBlank() ? "On target 0:00" : hoursVarianceLabel;
    }

    public MonthlyCalendarSummary(
            WorkDuration totalDuration,
            WorkDuration weekdayDuration,
            WorkDuration weekendDuration,
            WorkDuration paidLeaveDuration,
            int existingEntryCount,
            int missingWeekdayCount,
            int weekendWorkedCount,
            int paidLeaveCount,
            int warningCount
    ) {
        this(totalDuration, WorkDuration.zero(), "On target 0:00", weekdayDuration, weekendDuration, paidLeaveDuration,
                existingEntryCount, missingWeekdayCount, weekendWorkedCount, paidLeaveCount, warningCount);
    }

    public WorkDuration totalDuration() {
        return totalHoursWorked;
    }

    public String displayText() {
        return "Total Hours Worked " + totalHoursWorked.toDisplayText()
                + " | Total Hours Expected " + totalHoursExpected.toDisplayText()
                + " | Over/Less " + hoursVarianceLabel
                + " | Weekday " + weekdayDuration.toDisplayText()
                + " | Weekend " + weekendDuration.toDisplayText()
                + " | Paid leave " + paidLeaveDuration.toDisplayText()
                + " | Entries " + existingEntryCount
                + " | Missing weekdays " + missingWeekdayCount
                + " | Review warnings " + warningCount;
    }
}
