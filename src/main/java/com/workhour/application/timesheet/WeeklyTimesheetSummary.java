package com.workhour.application.timesheet;

import com.workhour.domain.value.WorkDuration;

import java.util.Objects;

public record WeeklyTimesheetSummary(
        WorkDuration totalHoursWorked,
        WorkDuration totalHoursExpected,
        String hoursVarianceLabel,
        int existingEntryCount,
        int weekendWorkedCount,
        int paidLeaveCount
) {
    public WeeklyTimesheetSummary {
        Objects.requireNonNull(totalHoursWorked, "totalHoursWorked cannot be null");
        Objects.requireNonNull(totalHoursExpected, "totalHoursExpected cannot be null");
        hoursVarianceLabel = hoursVarianceLabel == null || hoursVarianceLabel.isBlank() ? "On target 0:00" : hoursVarianceLabel;
    }

    public WeeklyTimesheetSummary(WorkDuration totalDuration, int existingEntryCount, int weekendWorkedCount, int paidLeaveCount) {
        this(totalDuration, WorkDuration.zero(), "On target 0:00", existingEntryCount, weekendWorkedCount, paidLeaveCount);
    }

    public WorkDuration totalDuration() {
        return totalHoursWorked;
    }

    public String displayText() {
        return "Total Hours Worked: " + totalHoursWorked.toDisplayText()
                + " | Total Hours Expected: " + totalHoursExpected.toDisplayText()
                + " | Over/Less: " + hoursVarianceLabel
                + " | Existing entries: " + existingEntryCount
                + " | Weekend worked: " + weekendWorkedCount
                + " | Paid leave: " + paidLeaveCount;
    }
}
