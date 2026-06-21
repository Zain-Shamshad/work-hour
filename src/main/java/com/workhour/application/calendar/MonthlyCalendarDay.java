package com.workhour.application.calendar;

import com.workhour.domain.model.DayType;
import com.workhour.domain.value.WorkDuration;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

public record MonthlyCalendarDay(
        LocalDate date,
        DayOfWeek dayOfWeek,
        DayType dayType,
        WorkDuration duration,
        String tags,
        String notes,
        Optional<UUID> entryId,
        boolean existingEntry,
        boolean weekend,
        boolean paidLeave,
        boolean warning
) {
    public MonthlyCalendarDay {
        Objects.requireNonNull(date, "date cannot be null");
        Objects.requireNonNull(dayOfWeek, "dayOfWeek cannot be null");
        Objects.requireNonNull(dayType, "dayType cannot be null");
        Objects.requireNonNull(duration, "duration cannot be null");
        tags = tags == null ? "" : tags.trim();
        notes = notes == null ? "" : notes.trim();
        entryId = entryId == null ? Optional.empty() : entryId;
    }

    public String shortStatusText() {
        if (!existingEntry) {
            return weekend ? "Weekend" : "No entry";
        }
        if (duration.totalMinutes() > 0) {
            return duration.toDisplayText();
        }
        return dayType.name().replace('_', ' ');
    }

    public String detailsText() {
        StringBuilder builder = new StringBuilder();
        builder.append(date).append(" - ").append(dayOfWeek).append(System.lineSeparator());
        builder.append("Type: ").append(dayType.name().replace('_', ' ')).append(System.lineSeparator());
        builder.append("Duration: ").append(duration.toDisplayText()).append(System.lineSeparator());
        if (!tags.isBlank()) {
            builder.append("Tags: ").append(tags).append(System.lineSeparator());
        }
        if (!notes.isBlank()) {
            builder.append("Notes: ").append(notes).append(System.lineSeparator());
        }
        if (warning) {
            builder.append("Warning: Review this day before payroll reporting.").append(System.lineSeparator());
        }
        entryId.ifPresent(id -> builder.append("Entry ID: ").append(id).append(System.lineSeparator()));
        return builder.toString().trim();
    }
}
