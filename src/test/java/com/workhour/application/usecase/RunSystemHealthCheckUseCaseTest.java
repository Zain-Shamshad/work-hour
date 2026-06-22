package com.workhour.application.usecase;

import com.workhour.application.repository.SystemHealthRepository;
import com.workhour.domain.diagnostics.HealthCheckResult;
import com.workhour.domain.diagnostics.SystemHealthReport;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class RunSystemHealthCheckUseCaseTest {

    @Test
    void delegatesToRepository() {
        SystemHealthReport expected = new SystemHealthReport(LocalDateTime.of(2026, 6, 21, 12, 0), List.of(
                HealthCheckResult.pass("Database", "Connected")
        ));
        SystemHealthRepository repository = () -> expected;
        RunSystemHealthCheckUseCase useCase = new RunSystemHealthCheckUseCase(repository);

        assertEquals(expected, useCase.execute());
    }
}
