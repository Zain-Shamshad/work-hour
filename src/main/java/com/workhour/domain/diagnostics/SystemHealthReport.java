package com.workhour.domain.diagnostics;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

public record SystemHealthReport(
        LocalDateTime generatedAt,
        List<HealthCheckResult> checks
) {
    public SystemHealthReport {
        generatedAt = generatedAt == null ? LocalDateTime.now() : generatedAt;
        checks = List.copyOf(Objects.requireNonNull(checks, "checks cannot be null"));
    }

    public long passCount() {
        return count(HealthCheckStatus.PASS);
    }

    public long warningCount() {
        return count(HealthCheckStatus.WARNING);
    }

    public long failCount() {
        return count(HealthCheckStatus.FAIL);
    }

    public boolean healthy() {
        return failCount() == 0;
    }

    private long count(HealthCheckStatus status) {
        return checks.stream().filter(check -> check.status() == status).count();
    }
}
