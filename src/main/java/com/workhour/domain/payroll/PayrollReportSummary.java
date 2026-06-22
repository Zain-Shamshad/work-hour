package com.workhour.domain.payroll;

import com.workhour.domain.value.WorkDuration;

import java.math.BigDecimal;
import java.util.Currency;
import java.util.Objects;

public record PayrollReportSummary(
        WorkDuration totalHoursWorked,
        WorkDuration totalHoursExpected,
        String hoursVarianceLabel,
        WorkDuration regularHours,
        WorkDuration weekendHours,
        WorkDuration doublePayHours,
        WorkDuration holidayHours,
        WorkDuration paidLeaveHours,
        WorkDuration unpaidHours,
        BigDecimal sourceGrossTotal,
        Currency sourceCurrency,
        BigDecimal convertedGrossTotal,
        BigDecimal expectedConvertedGrossTotal,
        BigDecimal convertedPayVariance,
        String payVarianceLabel,
        Currency displayCurrency,
        BigDecimal roundingDifference,
        int calculatedDayCount,
        int issueCount
) {
    public PayrollReportSummary {
        Objects.requireNonNull(totalHoursWorked, "totalHoursWorked cannot be null");
        Objects.requireNonNull(totalHoursExpected, "totalHoursExpected cannot be null");
        Objects.requireNonNull(sourceGrossTotal, "sourceGrossTotal cannot be null");
        Objects.requireNonNull(convertedGrossTotal, "convertedGrossTotal cannot be null");
        Objects.requireNonNull(expectedConvertedGrossTotal, "expectedConvertedGrossTotal cannot be null");
        Objects.requireNonNull(convertedPayVariance, "convertedPayVariance cannot be null");
        hoursVarianceLabel = hoursVarianceLabel == null || hoursVarianceLabel.isBlank() ? "On target 0:00" : hoursVarianceLabel;
        payVarianceLabel = payVarianceLabel == null || payVarianceLabel.isBlank() ? "On target" : payVarianceLabel;
    }

    public PayrollReportSummary(
            WorkDuration totalHours,
            WorkDuration regularHours,
            WorkDuration weekendHours,
            WorkDuration doublePayHours,
            WorkDuration holidayHours,
            WorkDuration paidLeaveHours,
            WorkDuration unpaidHours,
            BigDecimal sourceGrossTotal,
            Currency sourceCurrency,
            BigDecimal convertedGrossTotal,
            Currency displayCurrency,
            BigDecimal roundingDifference,
            int calculatedDayCount,
            int issueCount
    ) {
        this(totalHours, WorkDuration.zero(), "On target 0:00", regularHours, weekendHours, doublePayHours, holidayHours,
                paidLeaveHours, unpaidHours, sourceGrossTotal, sourceCurrency, convertedGrossTotal, BigDecimal.ZERO,
                convertedGrossTotal, "Over/Less not calculated", displayCurrency, roundingDifference, calculatedDayCount, issueCount);
    }

    public WorkDuration totalHours() {
        return totalHoursWorked;
    }
}
