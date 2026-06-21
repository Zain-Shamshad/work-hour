package com.workhour.domain.importing;

import com.workhour.domain.model.DayType;
import com.workhour.domain.value.WorkDuration;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

public record ImportEntryCorrectionCommand(
        UUID draftEntryId,
        LocalDate workDate,
        DayType dayType,
        WorkDuration dailyDuration,
        Optional<WorkDuration> cumulativeDuration,
        String tags,
        String notes,
        String rawLine
) {
    public ImportEntryCorrectionCommand {
        Objects.requireNonNull(draftEntryId, "draftEntryId cannot be null");
        Objects.requireNonNull(workDate, "workDate cannot be null");
        Objects.requireNonNull(dayType, "dayType cannot be null");
        dailyDuration = dailyDuration == null ? WorkDuration.zero() : dailyDuration;
        cumulativeDuration = cumulativeDuration == null ? Optional.empty() : cumulativeDuration;
        tags = tags == null ? "" : tags.strip();
        notes = notes == null ? "" : notes.strip();
        rawLine = rawLine == null ? "" : rawLine.strip();
    }

    public DayOfWeek dayOfWeek() {
        return workDate.getDayOfWeek();
    }

    public String normalizedWeekdayLabel() {
        String name = dayOfWeek().name().toLowerCase();
        return Character.toUpperCase(name.charAt(0)) + name.substring(1);
    }
}
