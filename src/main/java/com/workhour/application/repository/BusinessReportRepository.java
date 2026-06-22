package com.workhour.application.repository;

import com.workhour.application.reporting.BusinessReport;

import java.time.LocalDate;
import java.util.Currency;

public interface BusinessReportRepository {
    BusinessReport loadCombinedReport(LocalDate startDate, LocalDate endDate, Currency displayCurrency);
}
