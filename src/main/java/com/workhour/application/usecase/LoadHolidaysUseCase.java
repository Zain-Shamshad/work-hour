package com.workhour.application.usecase;

import com.workhour.application.repository.HolidayRepository;
import com.workhour.domain.configuration.Holiday;

import java.util.List;
import java.util.Objects;

public final class LoadHolidaysUseCase {
    private final HolidayRepository repository;

    public LoadHolidaysUseCase(HolidayRepository repository) {
        this.repository = Objects.requireNonNull(repository, "repository cannot be null");
    }

    public List<Holiday> execute() {
        return repository.findAllActive();
    }
}
