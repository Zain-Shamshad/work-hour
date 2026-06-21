package com.workhour.application.usecase;

import com.workhour.application.repository.WorkTagRepository;
import com.workhour.domain.configuration.WorkTag;

import java.util.List;
import java.util.Objects;

public final class LoadWorkTagsUseCase {
    private final WorkTagRepository repository;

    public LoadWorkTagsUseCase(WorkTagRepository repository) {
        this.repository = Objects.requireNonNull(repository, "repository cannot be null");
    }

    public List<WorkTag> execute() {
        return repository.findAllActive();
    }
}
