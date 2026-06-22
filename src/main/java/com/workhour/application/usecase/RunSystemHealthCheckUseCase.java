package com.workhour.application.usecase;

import com.workhour.application.repository.SystemHealthRepository;
import com.workhour.domain.diagnostics.SystemHealthReport;

import java.util.Objects;

public final class RunSystemHealthCheckUseCase {
    private final SystemHealthRepository repository;

    public RunSystemHealthCheckUseCase(SystemHealthRepository repository) {
        this.repository = Objects.requireNonNull(repository, "repository cannot be null");
    }

    public SystemHealthReport execute() {
        return repository.runChecks();
    }
}
