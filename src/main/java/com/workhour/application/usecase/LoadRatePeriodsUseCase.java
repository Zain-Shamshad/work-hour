package com.workhour.application.usecase;

import com.workhour.application.repository.RatePeriodRepository;
import com.workhour.domain.payroll.RatePeriod;

import java.util.List;
import java.util.Objects;

public final class LoadRatePeriodsUseCase {
    private final RatePeriodRepository repository;
    public LoadRatePeriodsUseCase(RatePeriodRepository repository) { this.repository = Objects.requireNonNull(repository, "repository cannot be null"); }
    public List<RatePeriod> execute() { return repository.findAll(); }
}
