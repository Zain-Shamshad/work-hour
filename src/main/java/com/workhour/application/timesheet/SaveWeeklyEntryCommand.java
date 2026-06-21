package com.workhour.application.timesheet;

import com.workhour.domain.model.DayType;

import java.time.LocalDate;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

public record SaveWeeklyEntryCommand(
        Optional<UUID> entryId,
        LocalDate workDate,
        DayType dayType,
        String durationText,
        String tags,
        String notes
) {
    public SaveWeeklyEntryCommand {
        Objects.requireNonNull(entryId, "entryId cannot be null");
        Objects.requireNonNull(workDate, "workDate cannot be null");
        Objects.requireNonNull(dayType, "dayType cannot be null");
        durationText = durationText == null ? "0:00" : durationText.trim();
        tags = tags == null ? "" : tags.trim();
        notes = notes == null ? "" : notes.trim();
    }
}
