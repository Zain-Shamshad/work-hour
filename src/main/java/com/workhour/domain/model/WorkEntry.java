package com.workhour.domain.model;

import com.workhour.domain.value.WorkDuration;

import java.time.LocalDate;
import java.util.Collections;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

public final class WorkEntry {

    private final UUID id;
    private final LocalDate workDate;
    private final DayType dayType;
    private final WorkDuration duration;
    private final Set<String> tags;
    private final String notes;
    private final String rawImportedValue;

    public WorkEntry(
            UUID id,
            LocalDate workDate,
            DayType dayType,
            WorkDuration duration,
            Set<String> tags,
            String notes,
            String rawImportedValue
    ) {
        this.id = Objects.requireNonNull(id, "id cannot be null");
        this.workDate = Objects.requireNonNull(workDate, "workDate cannot be null");
        this.dayType = Objects.requireNonNull(dayType, "dayType cannot be null");
        this.duration = Objects.requireNonNull(duration, "duration cannot be null");
        this.tags = tags == null ? Set.of() : Collections.unmodifiableSet(Set.copyOf(tags));
        this.notes = notes == null ? "" : notes.trim();
        this.rawImportedValue = rawImportedValue;
    }

    public UUID id() {
        return id;
    }

    public LocalDate workDate() {
        return workDate;
    }

    public DayType dayType() {
        return dayType;
    }

    public WorkDuration duration() {
        return duration;
    }

    public Set<String> tags() {
        return tags;
    }

    public String notes() {
        return notes;
    }

    public String rawImportedValue() {
        return rawImportedValue;
    }
}
