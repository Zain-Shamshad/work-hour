package com.workhour.domain.settings;

import java.nio.file.Path;
import java.time.DayOfWeek;
import java.util.Currency;
import java.util.Objects;

public record UserSettings(
        Currency baseCurrency,
        Currency displayCurrency,
        int moneyScale,
        String roundingModeName,
        DayOfWeek weekStartDay,
        Path backupFolder,
        boolean autoBackupBeforeRestore,
        String themeName
) {
    public UserSettings {
        baseCurrency = baseCurrency == null ? Currency.getInstance("USD") : baseCurrency;
        displayCurrency = displayCurrency == null ? Currency.getInstance("GBP") : displayCurrency;
        if (moneyScale < 0 || moneyScale > 8) {
            throw new IllegalArgumentException("Money scale must be between 0 and 8.");
        }
        roundingModeName = normalizeRoundingMode(roundingModeName);
        weekStartDay = weekStartDay == null ? DayOfWeek.MONDAY : weekStartDay;
        backupFolder = backupFolder == null ? defaultBackupFolder() : backupFolder.toAbsolutePath().normalize();
        themeName = themeName == null || themeName.isBlank() ? "LIGHT" : themeName.trim().toUpperCase();
    }

    public static UserSettings defaults() {
        return new UserSettings(
                Currency.getInstance("USD"),
                Currency.getInstance("GBP"),
                2,
                "HALF_UP",
                DayOfWeek.MONDAY,
                defaultBackupFolder(),
                true,
                "LIGHT"
        );
    }

    public static Path defaultBackupFolder() {
        return Path.of(System.getProperty("user.home", "."), ".workhour", "backups");
    }

    private static String normalizeRoundingMode(String value) {
        String normalized = value == null || value.isBlank() ? "HALF_UP" : value.trim().toUpperCase();
        Objects.requireNonNull(java.math.RoundingMode.valueOf(normalized), "rounding mode cannot be null");
        return normalized;
    }
}
