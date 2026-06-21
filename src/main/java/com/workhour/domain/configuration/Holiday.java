package com.workhour.domain.configuration;

import com.workhour.domain.model.DayType;
import com.workhour.domain.value.WorkDuration;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

public final class Holiday {
    private final UUID id;
    private final LocalDate holidayDate;
    private final String name;
    private final DayType dayType;
    private final WorkDuration paidDuration;
    private final Set<String> tags;
    private final String notes;
    private final boolean active;

    public Holiday(
            UUID id,
            LocalDate holidayDate,
            String name,
            DayType dayType,
            WorkDuration paidDuration,
            Set<String> tags,
            String notes,
            boolean active
    ) {
        this.id = Objects.requireNonNull(id, "id cannot be null");
        this.holidayDate = Objects.requireNonNull(holidayDate, "holidayDate cannot be null");
        if (name == null || name.trim().isBlank()) {
            throw new IllegalArgumentException("Holiday name is required.");
        }
        this.name = name.trim();
        this.dayType = dayType == null ? DayType.PAID_HOLIDAY : dayType;
        this.paidDuration = paidDuration == null ? WorkDuration.zero() : paidDuration;
        this.tags = tags == null ? Set.of() : Set.copyOf(tags);
        this.notes = notes == null ? "" : notes.trim();
        this.active = active;
    }

    public UUID id() { return id; }
    public LocalDate holidayDate() { return holidayDate; }
    public String name() { return name; }
    public DayType dayType() { return dayType; }
    public WorkDuration paidDuration() { return paidDuration; }
    public Set<String> tags() { return tags; }
    public String notes() { return notes; }
    public boolean active() { return active; }

    public String serializedTags() {
        return tags.stream().map(String::trim).filter(value -> !value.isBlank()).collect(Collectors.joining(", "));
    }

    public static Set<String> parseTags(String rawTags) {
        if (rawTags == null || rawTags.isBlank()) {
            return Set.of();
        }
        return Arrays.stream(rawTags.split(","))
                .map(String::trim)
                .filter(value -> !value.isBlank())
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }
}
