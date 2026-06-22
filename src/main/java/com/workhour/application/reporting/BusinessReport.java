package com.workhour.application.reporting;

import com.workhour.domain.value.WorkDuration;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Currency;
import java.util.List;
import java.util.Objects;

public record BusinessReport(
        LocalDate startDate,
        LocalDate endDate,
        WorkDuration totalHoursWorked,
        WorkDuration totalHoursExpected,
        String hoursVariance,
        BigDecimal calculatedPay,
        BigDecimal expectedPay,
        String payVariance,
        Currency displayCurrency,
        List<BusinessReportRow> rows
) {
    public BusinessReport {
        Objects.requireNonNull(startDate, "startDate cannot be null");
        Objects.requireNonNull(endDate, "endDate cannot be null");
        Objects.requireNonNull(rows, "rows cannot be null");
        rows = List.copyOf(rows);
    }
}
