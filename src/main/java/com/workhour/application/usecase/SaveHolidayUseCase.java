package com.workhour.application.usecase;

import com.workhour.application.repository.HolidayRepository;
import com.workhour.domain.configuration.Holiday;

import java.util.Objects;

public final class SaveHolidayUseCase {
    private final HolidayRepository repository;

    public SaveHolidayUseCase(HolidayRepository repository) {
        this.repository = Objects.requireNonNull(repository, "repository cannot be null");
    }

    public void execute(Holiday holiday) {
        repository.save(Objects.requireNonNull(holiday, "holiday cannot be null"));
    }
}
