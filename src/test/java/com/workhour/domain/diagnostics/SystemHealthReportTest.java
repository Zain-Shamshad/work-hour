package com.workhour.domain.diagnostics;

import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SystemHealthReportTest {

    @Test
    void summarizesPassWarningAndFailCounts() {
        SystemHealthReport report = new SystemHealthReport(LocalDateTime.of(2026, 6, 21, 10, 30), List.of(
                HealthCheckResult.pass("Database", "Connected"),
                HealthCheckResult.warning("Rates", "Missing coverage", "Add rates"),
                HealthCheckResult.fail("Java", "Too old", "Install Java 17")
        ));

        assertEquals(1, report.passCount());
        assertEquals(1, report.warningCount());
        assertEquals(1, report.failCount());
        assertFalse(report.healthy());
    }

    @Test
    void reportIsHealthyWhenThereAreNoFailures() {
        SystemHealthReport report = new SystemHealthReport(null, List.of(
                HealthCheckResult.pass("Database", "Connected"),
                HealthCheckResult.warning("Rates", "Missing coverage", "Add rates")
        ));

        assertTrue(report.healthy());
        assertEquals(1, report.passCount());
        assertEquals(1, report.warningCount());
        assertEquals(0, report.failCount());
    }
}
