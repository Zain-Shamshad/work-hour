package com.workhour.application.usecase;

import com.workhour.application.repository.HolidayRepository;

import java.util.Objects;
import java.util.UUID;

public final class DeactivateHolidayUseCase {
    private final HolidayRepository repository;

    public DeactivateHolidayUseCase(HolidayRepository repository) {
        this.repository = Objects.requireNonNull(repository, "repository cannot be null");
    }

    public void execute(UUID id) {
        repository.deactivate(Objects.requireNonNull(id, "id cannot be null"));
    }
}
