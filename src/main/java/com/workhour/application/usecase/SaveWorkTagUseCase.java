package com.workhour.application.usecase;

import com.workhour.application.repository.WorkTagRepository;
import com.workhour.domain.configuration.WorkTag;

import java.util.Objects;

public final class SaveWorkTagUseCase {
    private final WorkTagRepository repository;

    public SaveWorkTagUseCase(WorkTagRepository repository) {
        this.repository = Objects.requireNonNull(repository, "repository cannot be null");
    }

    public void execute(WorkTag tag) {
        repository.save(Objects.requireNonNull(tag, "tag cannot be null"));
    }
}
