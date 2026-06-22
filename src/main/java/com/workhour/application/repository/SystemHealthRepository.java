package com.workhour.application.repository;

import com.workhour.domain.diagnostics.SystemHealthReport;

public interface SystemHealthRepository {
    SystemHealthReport runChecks();
}
