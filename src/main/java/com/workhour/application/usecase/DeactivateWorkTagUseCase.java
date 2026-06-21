package com.workhour.application.usecase;

import com.workhour.application.repository.WorkTagRepository;

import java.util.Objects;
import java.util.UUID;

public final class DeactivateWorkTagUseCase {
    private final WorkTagRepository repository;

    public DeactivateWorkTagUseCase(WorkTagRepository repository) {
        this.repository = Objects.requireNonNull(repository, "repository cannot be null");
    }

    public void execute(UUID id) {
        repository.deactivate(Objects.requireNonNull(id, "id cannot be null"));
    }
}
