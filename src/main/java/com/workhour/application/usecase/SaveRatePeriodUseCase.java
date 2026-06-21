package com.workhour.application.usecase;

import com.workhour.application.repository.RatePeriodRepository;
import com.workhour.domain.payroll.RatePeriod;

import java.util.Objects;

public final class SaveRatePeriodUseCase {
    private final RatePeriodRepository repository;
    public SaveRatePeriodUseCase(RatePeriodRepository repository) { this.repository = Objects.requireNonNull(repository, "repository cannot be null"); }
    public void execute(RatePeriod ratePeriod) { repository.save(Objects.requireNonNull(ratePeriod, "ratePeriod cannot be null")); }
}
