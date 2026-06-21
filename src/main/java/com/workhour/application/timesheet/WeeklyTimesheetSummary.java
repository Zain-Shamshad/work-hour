package com.workhour.application.timesheet;

import com.workhour.domain.value.WorkDuration;

import java.util.Objects;

public record WeeklyTimesheetSummary(
        WorkDuration totalDuration,
        int existingEntryCount,
        int weekendWorkedCount,
        int paidLeaveCount
) {
    public WeeklyTimesheetSummary {
        Objects.requireNonNull(totalDuration, "totalDuration cannot be null");
    }

    public String displayText() {
        return "Total: " + totalDuration.toDisplayText()
                + " | Existing entries: " + existingEntryCount
                + " | Weekend worked: " + weekendWorkedCount
                + " | Paid leave: " + paidLeaveCount;
    }
}
