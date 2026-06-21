package com.workhour.domain.value;

import java.time.Duration;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class WorkDuration implements Comparable<WorkDuration> {

    private static final Pattern HOURS_MINUTES_PATTERN = Pattern.compile("^(\\d{1,6}):(\\d{2})$");

    private final int totalMinutes;

    private WorkDuration(int totalMinutes) {
        if (totalMinutes < 0) {
            throw new IllegalArgumentException("Work duration cannot be negative.");
        }

        this.totalMinutes = totalMinutes;
    }

    public static WorkDuration zero() {
        return new WorkDuration(0);
    }

    public static WorkDuration ofMinutes(int minutes) {
        return new WorkDuration(minutes);
    }

    public static WorkDuration fromDuration(Duration duration) {
        Objects.requireNonNull(duration, "duration cannot be null");

        if (duration.isNegative()) {
            throw new IllegalArgumentException("Work duration cannot be negative.");
        }

        long minutes = duration.toMinutes();
        if (minutes > Integer.MAX_VALUE) {
            throw new IllegalArgumentException("Work duration is too large.");
        }

        return new WorkDuration((int) minutes);
    }

    public static WorkDuration parseHoursMinutes(String rawValue) {
        if (rawValue == null || rawValue.isBlank()) {
            throw new IllegalArgumentException("Duration is required.");
        }

        String normalized = rawValue.trim();
        Matcher matcher = HOURS_MINUTES_PATTERN.matcher(normalized);

        if (!matcher.matches()) {
            throw new IllegalArgumentException("Duration must use H:mm or HH:mm format, for example 29:40.");
        }

        int hours = Integer.parseInt(matcher.group(1));
        int minutes = Integer.parseInt(matcher.group(2));

        if (minutes > 59) {
            throw new IllegalArgumentException("Duration minutes must be between 00 and 59.");
        }

        return new WorkDuration(Math.addExact(Math.multiplyExact(hours, 60), minutes));
    }

    public WorkDuration plus(WorkDuration other) {
        Objects.requireNonNull(other, "other cannot be null");
        return new WorkDuration(Math.addExact(this.totalMinutes, other.totalMinutes));
    }

    public int totalMinutes() {
        return totalMinutes;
    }

    public int hoursPart() {
        return totalMinutes / 60;
    }

    public int minutesPart() {
        return totalMinutes % 60;
    }

    public String toDisplayText() {
        return "%d:%02d".formatted(hoursPart(), minutesPart());
    }

    @Override
    public int compareTo(WorkDuration other) {
        return Integer.compare(this.totalMinutes, other.totalMinutes);
    }

    @Override
    public boolean equals(Object object) {
        if (this == object) {
            return true;
        }

        if (!(object instanceof WorkDuration other)) {
            return false;
        }

        return totalMinutes == other.totalMinutes;
    }

    @Override
    public int hashCode() {
        return Integer.hashCode(totalMinutes);
    }

    @Override
    public String toString() {
        return toDisplayText();
    }
}
