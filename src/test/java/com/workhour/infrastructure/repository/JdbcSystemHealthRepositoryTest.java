package com.workhour.infrastructure.repository;

import com.workhour.domain.diagnostics.HealthCheckStatus;
import com.workhour.domain.diagnostics.SystemHealthReport;
import com.workhour.infrastructure.database.DatabaseManager;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertTrue;

class JdbcSystemHealthRepositoryTest {

    @TempDir
    Path tempDir;

    @Test
    void initializedDatabasePassesCoreSchemaChecks() {
        DatabaseManager databaseManager = new DatabaseManager(tempDir.resolve("workhour-health-test").toString());
        JdbcSystemHealthRepository repository = new JdbcSystemHealthRepository(databaseManager);

        SystemHealthReport report = repository.runChecks();

        assertTrue(report.checks().stream().anyMatch(check ->
                "Database connection".equals(check.checkName()) && check.status() == HealthCheckStatus.PASS));
        assertTrue(report.checks().stream().anyMatch(check ->
                "Database schema".equals(check.checkName()) && check.status() == HealthCheckStatus.PASS));
        assertTrue(report.checks().stream().anyMatch(check ->
                "Default settings".equals(check.checkName()) && check.status() == HealthCheckStatus.PASS));
        assertTrue(report.checks().stream().noneMatch(check -> check.status() == HealthCheckStatus.FAIL));
    }
}
