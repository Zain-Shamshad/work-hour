package com.workhour.application.repository;

import com.workhour.domain.audit.AuditLogEntry;
import com.workhour.domain.audit.AuditLogFilter;

import java.util.List;

public interface AuditLogRepository {
    List<AuditLogEntry> find(AuditLogFilter filter);
    List<String> findEventTypes();
}
