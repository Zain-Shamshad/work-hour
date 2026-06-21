package com.workhour.application.timesheet;

import java.time.LocalDate;
import java.util.List;
import java.util.Objects;

public record WeeklyTimesheet(
        LocalDate weekStart,
        LocalDate weekEnd,
        List<WeeklyTimesheetRow> rows,
        WeeklyTimesheetSummary summary
) {
    public WeeklyTimesheet {
        Objects.requireNonNull(weekStart, "weekStart cannot be null");
        Objects.requireNonNull(weekEnd, "weekEnd cannot be null");
        Objects.requireNonNull(rows, "rows cannot be null");
        Objects.requireNonNull(summary, "summary cannot be null");
        rows = List.copyOf(rows);
    }
}
