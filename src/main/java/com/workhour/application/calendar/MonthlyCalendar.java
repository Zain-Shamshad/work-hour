package com.workhour.application.calendar;

import java.time.YearMonth;
import java.util.List;
import java.util.Objects;

public record MonthlyCalendar(
        YearMonth month,
        List<MonthlyCalendarDay> days,
        MonthlyCalendarSummary summary
) {
    public MonthlyCalendar {
        Objects.requireNonNull(month, "month cannot be null");
        days = List.copyOf(Objects.requireNonNull(days, "days cannot be null"));
        Objects.requireNonNull(summary, "summary cannot be null");
    }
}
