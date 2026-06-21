package com.workhour.domain.payroll;

import java.time.LocalDate;
import java.util.List;

public record PayrollReport(
        LocalDate startDate,
        LocalDate endDate,
        PayrollReportSummary summary,
        List<PayrollDayCalculation> dayCalculations,
        List<String> issues
) { }
