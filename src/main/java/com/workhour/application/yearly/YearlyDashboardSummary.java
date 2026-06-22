package com.workhour.application.yearly;

import com.workhour.domain.value.WorkDuration;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.YearMonth;
import java.util.Objects;
import java.util.Optional;

public record YearlyDashboardSummary(
        WorkDuration totalHoursWorked,
        WorkDuration totalHoursExpected,
        String hoursVarianceLabel,
        WorkDuration paidDuration,
        WorkDuration unpaidDuration,
        WorkDuration averageWeeklyDuration,
        Optional<YearMonth> highestMonth,
        Optional<YearMonth> lowestMonth,
        int entryCount,
        int missingWeekdayCount,
        int holidayCount,
        int weekendWorkedCount,
        int specialLeaveCount,
        int warningCount
) {

    public YearlyDashboardSummary {
        Objects.requireNonNull(totalHoursWorked, "totalHoursWorked cannot be null");
        Objects.requireNonNull(totalHoursExpected, "totalHoursExpected cannot be null");
        Objects.requireNonNull(paidDuration, "paidDuration cannot be null");
        Objects.requireNonNull(unpaidDuration, "unpaidDuration cannot be null");
        Objects.requireNonNull(averageWeeklyDuration, "averageWeeklyDuration cannot be null");
        hoursVarianceLabel = hoursVarianceLabel == null || hoursVarianceLabel.isBlank() ? "On target 0:00" : hoursVarianceLabel;
        highestMonth = highestMonth == null ? Optional.empty() : highestMonth;
        lowestMonth = lowestMonth == null ? Optional.empty() : lowestMonth;
        if (entryCount < 0 || missingWeekdayCount < 0 || holidayCount < 0 || weekendWorkedCount < 0 || specialLeaveCount < 0 || warningCount < 0) {
            throw new IllegalArgumentException("Yearly dashboard summary counts cannot be negative.");
        }
    }

    public YearlyDashboardSummary(
            WorkDuration totalDuration,
            WorkDuration paidDuration,
            WorkDuration unpaidDuration,
            WorkDuration averageWeeklyDuration,
            Optional<YearMonth> highestMonth,
            Optional<YearMonth> lowestMonth,
            int entryCount,
            int missingWeekdayCount,
            int holidayCount,
            int weekendWorkedCount,
            int specialLeaveCount,
            int warningCount
    ) {
        this(totalDuration, WorkDuration.zero(), "On target 0:00", paidDuration, unpaidDuration, averageWeeklyDuration, highestMonth, lowestMonth,
                entryCount, missingWeekdayCount, holidayCount, weekendWorkedCount, specialLeaveCount, warningCount);
    }

    public WorkDuration totalDuration() {
        return totalHoursWorked;
    }

    public String paidPercentText() {
        if (totalHoursWorked.totalMinutes() == 0) {
            return "0.00%";
        }
        BigDecimal paid = BigDecimal.valueOf(paidDuration.totalMinutes());
        BigDecimal total = BigDecimal.valueOf(totalHoursWorked.totalMinutes());
        return paid.multiply(BigDecimal.valueOf(100))
                .divide(total, 2, RoundingMode.HALF_UP)
                .toPlainString() + "%";
    }

    public String highestMonthLabel() {
        return highestMonth.map(month -> month.getMonth().name() + " " + month.getYear()).orElse("N/A");
    }

    public String lowestMonthLabel() {
        return lowestMonth.map(month -> month.getMonth().name() + " " + month.getYear()).orElse("N/A");
    }
}
