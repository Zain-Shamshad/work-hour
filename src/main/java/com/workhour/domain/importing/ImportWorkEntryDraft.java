package com.workhour.domain.importing;

import com.workhour.domain.model.DayType;
import com.workhour.domain.value.WorkDuration;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

public record ImportWorkEntryDraft(
        UUID draftEntryId,
        UUID importedFileId,
        UUID batchId,
        LocalDate workDate,
        DayOfWeek dayOfWeek,
        DayType dayType,
        WorkDuration dailyDuration,
        Optional<WorkDuration> cumulativeDuration,
        String rawWeekdayLabel,
        String normalizedWeekdayLabel,
        String tags,
        String notes,
        String rawLine,
        ImportWorkEntryStatus status
) {
    public ImportWorkEntryDraft {
        Objects.requireNonNull(draftEntryId, "draftEntryId cannot be null");
        Objects.requireNonNull(importedFileId, "importedFileId cannot be null");
        Objects.requireNonNull(batchId, "batchId cannot be null");
        Objects.requireNonNull(workDate, "workDate cannot be null");
        Objects.requireNonNull(dayOfWeek, "dayOfWeek cannot be null");
        Objects.requireNonNull(dayType, "dayType cannot be null");
        dailyDuration = dailyDuration == null ? WorkDuration.zero() : dailyDuration;
        cumulativeDuration = cumulativeDuration == null ? Optional.empty() : cumulativeDuration;
        rawWeekdayLabel = rawWeekdayLabel == null ? "" : rawWeekdayLabel;
        normalizedWeekdayLabel = normalizedWeekdayLabel == null ? "" : normalizedWeekdayLabel;
        tags = tags == null ? "" : tags;
        notes = notes == null ? "" : notes;
        rawLine = rawLine == null ? "" : rawLine;
        Objects.requireNonNull(status, "status cannot be null");
    }
}
