package com.workhour.domain.configuration;

import com.workhour.domain.model.DayType;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;
import java.util.UUID;

public final class WorkTag {
    private final UUID id;
    private final String name;
    private final DayType defaultDayType;
    private final boolean paidByDefault;
    private final BigDecimal payMultiplier;
    private final String colorHex;
    private final String notes;
    private final boolean active;

    public WorkTag(
            UUID id,
            String name,
            DayType defaultDayType,
            boolean paidByDefault,
            BigDecimal payMultiplier,
            String colorHex,
            String notes,
            boolean active
    ) {
        this.id = Objects.requireNonNull(id, "id cannot be null");
        if (name == null || name.trim().isBlank()) {
            throw new IllegalArgumentException("Tag name is required.");
        }
        this.name = name.trim();
        this.defaultDayType = defaultDayType == null ? DayType.CUSTOM_TAGGED_DAY : defaultDayType;
        this.paidByDefault = paidByDefault;
        this.payMultiplier = normalizeMultiplier(payMultiplier);
        this.colorHex = colorHex == null || colorHex.trim().isBlank() ? "#607D8B" : colorHex.trim();
        this.notes = notes == null ? "" : notes.trim();
        this.active = active;
    }

    public UUID id() { return id; }
    public String name() { return name; }
    public DayType defaultDayType() { return defaultDayType; }
    public boolean paidByDefault() { return paidByDefault; }
    public BigDecimal payMultiplier() { return payMultiplier; }
    public String colorHex() { return colorHex; }
    public String notes() { return notes; }
    public boolean active() { return active; }

    public WorkTag deactivate() {
        return new WorkTag(id, name, defaultDayType, paidByDefault, payMultiplier, colorHex, notes, false);
    }

    private BigDecimal normalizeMultiplier(BigDecimal value) {
        BigDecimal normalized = value == null ? BigDecimal.ONE : value;
        if (normalized.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Tag pay multiplier cannot be negative.");
        }
        return normalized.setScale(2, RoundingMode.HALF_UP);
    }
}
