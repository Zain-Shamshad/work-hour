package com.workhour.application.dashboard;

import com.workhour.domain.value.WorkDuration;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Currency;
import java.util.List;
import java.util.Objects;

public record DashboardSummary(
        String profileName,
        String profileRole,
        String employeeCode,
        WorkDuration expectedPerWorkDay,
        LocalDate today,
        boolean todayExpectedWorkDay,
        boolean todayHasEntry,
        WorkDuration todayWorked,
        String todayStatus,
        WorkDuration weekWorked,
        WorkDuration weekExpected,
        String weekVariance,
        WorkDuration monthWorked,
        WorkDuration monthExpected,
        String monthVariance,
        WorkDuration yearWorked,
        WorkDuration yearExpected,
        String yearVariance,
        BigDecimal monthPay,
        BigDecimal monthExpectedPay,
        String payVariance,
        Currency displayCurrency,
        int validationIssueCount,
        List<DayCell> monthCells,
        List<ChartPoint> lastMonthPoints
) {
    public DashboardSummary {
        Objects.requireNonNull(profileName, "profileName cannot be null");
        profileRole = profileRole == null ? "" : profileRole;
        employeeCode = employeeCode == null ? "" : employeeCode;
        Objects.requireNonNull(expectedPerWorkDay, "expectedPerWorkDay cannot be null");
        Objects.requireNonNull(today, "today cannot be null");
        Objects.requireNonNull(todayWorked, "todayWorked cannot be null");
        todayStatus = todayStatus == null ? "" : todayStatus;
        Objects.requireNonNull(weekWorked, "weekWorked cannot be null");
        Objects.requireNonNull(weekExpected, "weekExpected cannot be null");
        Objects.requireNonNull(monthWorked, "monthWorked cannot be null");
        Objects.requireNonNull(monthExpected, "monthExpected cannot be null");
        Objects.requireNonNull(yearWorked, "yearWorked cannot be null");
        Objects.requireNonNull(yearExpected, "yearExpected cannot be null");
        Objects.requireNonNull(monthPay, "monthPay cannot be null");
        Objects.requireNonNull(monthExpectedPay, "monthExpectedPay cannot be null");
        Objects.requireNonNull(displayCurrency, "displayCurrency cannot be null");
        monthCells = monthCells == null ? List.of() : List.copyOf(monthCells);
        lastMonthPoints = lastMonthPoints == null ? List.of() : List.copyOf(lastMonthPoints);
    }

    public YearMonth currentMonth() {
        return YearMonth.from(today);
    }

    public record DayCell(LocalDate date, boolean currentMonth, boolean expectedWorkDay, boolean hasEntry, WorkDuration worked) { }
    public record ChartPoint(String label, WorkDuration worked, WorkDuration expected) { }
}
