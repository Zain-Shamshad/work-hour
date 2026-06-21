package com.workhour.domain.payroll;

import com.workhour.domain.value.WorkDuration;

import java.math.BigDecimal;
import java.util.Currency;

public record PayrollReportSummary(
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
) { }
