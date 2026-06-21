package com.workhour.application.timesheet;

import com.workhour.domain.validation.ValidationResult;

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

public record SaveWeeklyEntryResult(
        boolean saved,
        Optional<UUID> entryId,
        ValidationResult validationResult
) {
    public SaveWeeklyEntryResult {
        Objects.requireNonNull(entryId, "entryId cannot be null");
        Objects.requireNonNull(validationResult, "validationResult cannot be null");
    }

    public static SaveWeeklyEntryResult notSaved(ValidationResult validationResult) {
        return new SaveWeeklyEntryResult(false, Optional.empty(), validationResult);
    }

    public static SaveWeeklyEntryResult saved(UUID entryId, ValidationResult validationResult) {
        return new SaveWeeklyEntryResult(true, Optional.of(entryId), validationResult);
    }
}
