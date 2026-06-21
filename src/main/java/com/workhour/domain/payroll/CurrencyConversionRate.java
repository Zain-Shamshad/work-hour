package com.workhour.domain.payroll;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Currency;
import java.util.Objects;
import java.util.UUID;

public final class CurrencyConversionRate {
    private final UUID id;
    private final Currency fromCurrency;
    private final Currency toCurrency;
    private final BigDecimal conversionRate;
    private final LocalDate effectiveFrom;
    private final String notes;

    public CurrencyConversionRate(UUID id, Currency fromCurrency, Currency toCurrency, BigDecimal conversionRate, LocalDate effectiveFrom, String notes) {
        this.id = Objects.requireNonNull(id, "id cannot be null");
        this.fromCurrency = Objects.requireNonNull(fromCurrency, "fromCurrency cannot be null");
        this.toCurrency = Objects.requireNonNull(toCurrency, "toCurrency cannot be null");
        this.conversionRate = Objects.requireNonNull(conversionRate, "conversionRate cannot be null");
        this.effectiveFrom = Objects.requireNonNull(effectiveFrom, "effectiveFrom cannot be null");
        this.notes = notes == null ? "" : notes.trim();
        if (conversionRate.signum() < 0) {
            throw new IllegalArgumentException("Currency conversion rate cannot be negative.");
        }
    }

    public UUID id() { return id; }
    public Currency fromCurrency() { return fromCurrency; }
    public Currency toCurrency() { return toCurrency; }
    public BigDecimal conversionRate() { return conversionRate; }
    public LocalDate effectiveFrom() { return effectiveFrom; }
    public String notes() { return notes; }

    public boolean appliesTo(Currency from, Currency to, LocalDate date) {
        return fromCurrency.equals(from) && toCurrency.equals(to) && !date.isBefore(effectiveFrom);
    }
}
