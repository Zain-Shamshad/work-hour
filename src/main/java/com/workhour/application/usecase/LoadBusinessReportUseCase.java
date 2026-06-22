package com.workhour.application.usecase;

import com.workhour.application.repository.BusinessReportRepository;
import com.workhour.application.reporting.BusinessReport;

import java.time.LocalDate;
import java.util.Currency;
import java.util.Objects;

public final class LoadBusinessReportUseCase {
    private final BusinessReportRepository businessReportRepository;
    public LoadBusinessReportUseCase(BusinessReportRepository businessReportRepository) {
        this.businessReportRepository = Objects.requireNonNull(businessReportRepository, "businessReportRepository cannot be null");
    }
    public BusinessReport execute(LocalDate startDate, LocalDate endDate, Currency displayCurrency) {
        Objects.requireNonNull(startDate, "startDate cannot be null");
        Objects.requireNonNull(endDate, "endDate cannot be null");
        Objects.requireNonNull(displayCurrency, "displayCurrency cannot be null");
        if (endDate.isBefore(startDate)) {
            throw new IllegalArgumentException("End date cannot be before start date.");
        }
        return businessReportRepository.loadCombinedReport(startDate, endDate, displayCurrency);
    }
}
