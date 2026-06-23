package com.workhour.application.usecase;

import com.workhour.domain.settings.UserSettings;
import com.workhour.domain.value.WorkDuration;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.Objects;

public final class ExpectedHoursCalculator {
    private final int expectedMinutesPerWorkDay;

    public ExpectedHoursCalculator(UserSettings settings) {
        Objects.requireNonNull(settings, "settings cannot be null");
        this.expectedMinutesPerWorkDay = settings.expectedWorkMinutesPerDay();
    }

    public ExpectedHoursCalculator(int expectedMinutesPerWorkDay) {
        if (expectedMinutesPerWorkDay < 0 || expectedMinutesPerWorkDay > 24 * 60) {
            throw new IllegalArgumentException("Expected work minutes per day must be between 0 and 1440.");
        }
        this.expectedMinutesPerWorkDay = expectedMinutesPerWorkDay;
    }

    public WorkDuration expectedForRange(LocalDate startInclusive, LocalDate endInclusive) {
        Objects.requireNonNull(startInclusive, "startInclusive cannot be null");
        Objects.requireNonNull(endInclusive, "endInclusive cannot be null");
        if (endInclusive.isBefore(startInclusive)) {
            return WorkDuration.zero();
        }
        int total = 0;
        for (LocalDate date = startInclusive; !date.isAfter(endInclusive); date = date.plusDays(1)) {
            if (isExpectedWorkDay(date)) {
                total = Math.addExact(total, expectedMinutesPerWorkDay);
            }
        }
        return WorkDuration.ofMinutes(total);
    }

    public WorkDuration variance(WorkDuration worked, WorkDuration expected) {
        Objects.requireNonNull(worked, "worked cannot be null");
        Objects.requireNonNull(expected, "expected cannot be null");
        return WorkDuration.ofMinutes(Math.abs(worked.totalMinutes() - expected.totalMinutes()));
    }

    public String varianceLabel(WorkDuration worked, WorkDuration expected) {
        int diff = worked.totalMinutes() - expected.totalMinutes();
        if (diff == 0) {
            return "On target 0:00";
        }
        WorkDuration absolute = WorkDuration.ofMinutes(Math.abs(diff));
        return diff > 0 ? "Over " + absolute.toDisplayText() : "Less " + absolute.toDisplayText();
    }

    private boolean isExpectedWorkDay(LocalDate date) {
        DayOfWeek day = date.getDayOfWeek();
        return day != DayOfWeek.SATURDAY && day != DayOfWeek.SUNDAY;
    }
}
