package com.workhour.application.yearly;

import java.time.Year;
import java.util.List;
import java.util.Objects;

public record YearlyDashboard(
        Year year,
        List<YearlyMonthSummary> months,
        YearlyDashboardSummary summary
) {

    public YearlyDashboard {
        Objects.requireNonNull(year, "year cannot be null");
        months = List.copyOf(Objects.requireNonNull(months, "months cannot be null"));
        Objects.requireNonNull(summary, "summary cannot be null");
        if (months.size() != 12) {
            throw new IllegalArgumentException("A yearly dashboard must contain exactly 12 monthly summaries.");
        }
    }
}
