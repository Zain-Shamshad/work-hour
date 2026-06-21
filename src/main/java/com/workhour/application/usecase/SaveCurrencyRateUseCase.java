package com.workhour.application.usecase;

import com.workhour.application.repository.CurrencyConversionRateRepository;
import com.workhour.domain.payroll.CurrencyConversionRate;

import java.util.Objects;

public final class SaveCurrencyRateUseCase {
    private final CurrencyConversionRateRepository repository;
    public SaveCurrencyRateUseCase(CurrencyConversionRateRepository repository) { this.repository = Objects.requireNonNull(repository, "repository cannot be null"); }
    public void execute(CurrencyConversionRate conversionRate) { repository.save(Objects.requireNonNull(conversionRate, "conversionRate cannot be null")); }
}
