package com.workhour.domain.payroll;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Currency;
import java.util.Objects;
import java.util.UUID;

public final class RatePeriod {
    private final UUID id;
    private final LocalDate effectiveFrom;
    private final LocalDate effectiveTo;
    private final BigDecimal hourlyRate;
    private final Currency currency;
    private final String notes;

    public RatePeriod(UUID id, LocalDate effectiveFrom, LocalDate effectiveTo, BigDecimal hourlyRate, Currency currency, String notes) {
        this.id = Objects.requireNonNull(id, "id cannot be null");
        this.effectiveFrom = Objects.requireNonNull(effectiveFrom, "effectiveFrom cannot be null");
        this.hourlyRate = Objects.requireNonNull(hourlyRate, "hourlyRate cannot be null");
        this.currency = Objects.requireNonNull(currency, "currency cannot be null");
        this.notes = notes == null ? "" : notes.trim();
        if (effectiveTo != null && effectiveTo.isBefore(effectiveFrom)) {
            throw new IllegalArgumentException("Rate period end date cannot be before start date.");
        }
        if (hourlyRate.signum() < 0) {
            throw new IllegalArgumentException("Hourly rate cannot be negative.");
        }
        this.effectiveTo = effectiveTo;
    }

    public UUID id() { return id; }
    public LocalDate effectiveFrom() { return effectiveFrom; }
    public LocalDate effectiveTo() { return effectiveTo; }
    public BigDecimal hourlyRate() { return hourlyRate; }
    public Currency currency() { return currency; }
    public String notes() { return notes; }

    public boolean appliesTo(LocalDate date) {
        Objects.requireNonNull(date, "date cannot be null");
        return !date.isBefore(effectiveFrom) && (effectiveTo == null || !date.isAfter(effectiveTo));
    }

    public String displayRange() {
        return effectiveFrom + " to " + (effectiveTo == null ? "open" : effectiveTo.toString());
    }
}
