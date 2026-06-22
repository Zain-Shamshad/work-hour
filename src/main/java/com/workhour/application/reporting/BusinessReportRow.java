package com.workhour.application.reporting;

import com.workhour.domain.value.WorkDuration;

import java.math.BigDecimal;
import java.util.Currency;
import java.util.Objects;
import java.util.UUID;

public record BusinessReportRow(
        UUID profileId,
        String profileName,
        WorkDuration totalHoursWorked,
        WorkDuration totalHoursExpected,
        String hoursVariance,
        BigDecimal calculatedPay,
        BigDecimal expectedPay,
        String payVariance,
        Currency displayCurrency,
        int entryCount
) {
    public BusinessReportRow {
        Objects.requireNonNull(profileId, "profileId cannot be null");
        Objects.requireNonNull(profileName, "profileName cannot be null");
        Objects.requireNonNull(totalHoursWorked, "totalHoursWorked cannot be null");
        Objects.requireNonNull(totalHoursExpected, "totalHoursExpected cannot be null");
        Objects.requireNonNull(calculatedPay, "calculatedPay cannot be null");
        Objects.requireNonNull(expectedPay, "expectedPay cannot be null");
        Objects.requireNonNull(displayCurrency, "displayCurrency cannot be null");
    }
}
