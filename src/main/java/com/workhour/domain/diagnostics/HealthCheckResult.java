package com.workhour.domain.diagnostics;

import java.util.Objects;

public record HealthCheckResult(
        String checkName,
        HealthCheckStatus status,
        String details,
        String action
) {
    public HealthCheckResult {
        if (checkName == null || checkName.isBlank()) {
            throw new IllegalArgumentException("checkName is required");
        }
        Objects.requireNonNull(status, "status cannot be null");
        details = details == null ? "" : details;
        action = action == null ? "" : action;
    }

    public static HealthCheckResult pass(String checkName, String details) {
        return new HealthCheckResult(checkName, HealthCheckStatus.PASS, details, "No action needed.");
    }

    public static HealthCheckResult warning(String checkName, String details, String action) {
        return new HealthCheckResult(checkName, HealthCheckStatus.WARNING, details, action);
    }

    public static HealthCheckResult fail(String checkName, String details, String action) {
        return new HealthCheckResult(checkName, HealthCheckStatus.FAIL, details, action);
    }
}
