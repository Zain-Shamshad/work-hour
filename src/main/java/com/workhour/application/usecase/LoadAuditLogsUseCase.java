package com.workhour.application.usecase;

import com.workhour.application.repository.AuditLogRepository;
import com.workhour.domain.audit.AuditLogEntry;
import com.workhour.domain.audit.AuditLogFilter;

import java.util.List;
import java.util.Objects;

public final class LoadAuditLogsUseCase {
    private final AuditLogRepository repository;

    public LoadAuditLogsUseCase(AuditLogRepository repository) {
        this.repository = Objects.requireNonNull(repository, "repository cannot be null");
    }

    public List<AuditLogEntry> execute(AuditLogFilter filter) {
        return repository.find(filter == null ? AuditLogFilter.recent() : filter);
    }

    public List<String> eventTypes() {
        return repository.findEventTypes();
    }
}
