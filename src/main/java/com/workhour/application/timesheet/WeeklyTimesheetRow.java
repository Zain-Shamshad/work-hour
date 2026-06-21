package com.workhour.application.timesheet;

import com.workhour.domain.model.DayType;
import com.workhour.domain.value.WorkDuration;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

public record WeeklyTimesheetRow(
        Optional<UUID> entryId,
        DayOfWeek dayOfWeek,
        LocalDate workDate,
        DayType dayType,
        WorkDuration duration,
        String tags,
        String notes,
        boolean existingEntry
) {
    public WeeklyTimesheetRow {
        Objects.requireNonNull(entryId, "entryId cannot be null");
        Objects.requireNonNull(dayOfWeek, "dayOfWeek cannot be null");
        Objects.requireNonNull(workDate, "workDate cannot be null");
        Objects.requireNonNull(dayType, "dayType cannot be null");
        Objects.requireNonNull(duration, "duration cannot be null");
        tags = tags == null ? "" : tags.trim();
        notes = notes == null ? "" : notes.trim();
    }
}
