package com.workhour.application.usecase;

import com.workhour.application.repository.CurrencyConversionRateRepository;
import com.workhour.domain.payroll.CurrencyConversionRate;

import java.util.List;
import java.util.Objects;

public final class LoadCurrencyRatesUseCase {
    private final CurrencyConversionRateRepository repository;
    public LoadCurrencyRatesUseCase(CurrencyConversionRateRepository repository) { this.repository = Objects.requireNonNull(repository, "repository cannot be null"); }
    public List<CurrencyConversionRate> execute() { return repository.findAll(); }
}
