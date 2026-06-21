package com.workhour.domain.importing;

import com.workhour.domain.model.DayType;
import com.workhour.domain.value.WorkDuration;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.Collections;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

public record ImportedWorkEntry(
        LocalDate workDate,
        DayOfWeek dayOfWeek,
        String rawWeekdayLabel,
        String normalizedWeekdayLabel,
        WorkDuration dailyDuration,
        Optional<WorkDuration> cumulativeDuration,
        DayType dayType,
        Set<String> tags,
        String notes,
        String rawLine
) {
    public ImportedWorkEntry {
        Objects.requireNonNull(workDate, "workDate cannot be null");
        Objects.requireNonNull(dayOfWeek, "dayOfWeek cannot be null");
        Objects.requireNonNull(rawWeekdayLabel, "rawWeekdayLabel cannot be null");
        Objects.requireNonNull(normalizedWeekdayLabel, "normalizedWeekdayLabel cannot be null");
        Objects.requireNonNull(dailyDuration, "dailyDuration cannot be null");
        cumulativeDuration = cumulativeDuration == null ? Optional.empty() : cumulativeDuration;
        Objects.requireNonNull(dayType, "dayType cannot be null");
        tags = tags == null ? Set.of() : Collections.unmodifiableSet(Set.copyOf(tags));
        notes = notes == null ? "" : notes.strip();
        rawLine = rawLine == null ? "" : rawLine;
    }

    public boolean isWeekend() {
        return dayOfWeek == DayOfWeek.SATURDAY || dayOfWeek == DayOfWeek.SUNDAY;
    }
}
