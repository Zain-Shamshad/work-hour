package com.workhour.application.calendar;

import com.workhour.domain.value.WorkDuration;

import java.util.Objects;

public record MonthlyCalendarSummary(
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
    public MonthlyCalendarSummary {
        Objects.requireNonNull(totalDuration, "totalDuration cannot be null");
        Objects.requireNonNull(weekdayDuration, "weekdayDuration cannot be null");
        Objects.requireNonNull(weekendDuration, "weekendDuration cannot be null");
        Objects.requireNonNull(paidLeaveDuration, "paidLeaveDuration cannot be null");
    }

    public String displayText() {
        return "Total " + totalDuration.toDisplayText()
                + " | Weekday " + weekdayDuration.toDisplayText()
                + " | Weekend " + weekendDuration.toDisplayText()
                + " | Paid leave " + paidLeaveDuration.toDisplayText()
                + " | Entries " + existingEntryCount
                + " | Missing weekdays " + missingWeekdayCount
                + " | Review warnings " + warningCount;
    }
}
