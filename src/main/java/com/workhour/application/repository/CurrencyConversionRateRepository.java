package com.workhour.application.repository;

import com.workhour.domain.payroll.CurrencyConversionRate;

import java.time.LocalDate;
import java.util.Currency;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CurrencyConversionRateRepository {
    List<CurrencyConversionRate> findAll();
    Optional<CurrencyConversionRate> findApplicableRate(Currency fromCurrency, Currency toCurrency, LocalDate workDate);
    void save(CurrencyConversionRate conversionRate);
    void delete(UUID id);
}
