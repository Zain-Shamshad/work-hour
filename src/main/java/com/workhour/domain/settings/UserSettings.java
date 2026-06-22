package com.workhour.domain.settings;

import java.nio.file.Path;
import java.time.DayOfWeek;
import java.util.Currency;
import java.util.Objects;
import java.util.UUID;

public record UserSettings(
        Currency baseCurrency,
        Currency displayCurrency,
        int moneyScale,
        int rateScale,
        String roundingModeName,
        DayOfWeek weekStartDay,
        Path backupFolder,
        boolean autoBackupBeforeRestore,
        String themeName,
        int expectedWorkMinutesPerDay,
        UUID currentProfileId
) {
    public static final UUID DEFAULT_PROFILE_ID = UUID.fromString("00000000-0000-0000-0000-000000000001");

    public UserSettings {
        baseCurrency = baseCurrency == null ? Currency.getInstance("USD") : baseCurrency;
        displayCurrency = displayCurrency == null ? Currency.getInstance("GBP") : displayCurrency;
        if (moneyScale < 0 || moneyScale > 8) {
            throw new IllegalArgumentException("Money scale must be between 0 and 8.");
        }
        if (rateScale < 0 || rateScale > 8) {
            throw new IllegalArgumentException("Rate scale must be between 0 and 8.");
        }
        roundingModeName = normalizeRoundingMode(roundingModeName);
        weekStartDay = weekStartDay == null ? DayOfWeek.MONDAY : weekStartDay;
        backupFolder = backupFolder == null ? defaultBackupFolder() : backupFolder.toAbsolutePath().normalize();
        themeName = themeName == null || themeName.isBlank() ? "DARK" : themeName.trim().toUpperCase();
        if (expectedWorkMinutesPerDay < 0 || expectedWorkMinutesPerDay > 24 * 60) {
            throw new IllegalArgumentException("Expected work minutes per day must be between 0 and 1440.");
        }
        currentProfileId = currentProfileId == null ? DEFAULT_PROFILE_ID : currentProfileId;
    }


    public UserSettings(
            Currency baseCurrency,
            Currency displayCurrency,
            int moneyScale,
            int rateScale,
            String roundingModeName,
            DayOfWeek weekStartDay,
            Path backupFolder,
            boolean autoBackupBeforeRestore,
            String themeName
    ) {
        this(baseCurrency, displayCurrency, moneyScale, rateScale, roundingModeName, weekStartDay, backupFolder,
                autoBackupBeforeRestore, themeName, 8 * 60, DEFAULT_PROFILE_ID);
    }

    public UserSettings(
            Currency baseCurrency,
            Currency displayCurrency,
            int moneyScale,
            String roundingModeName,
            DayOfWeek weekStartDay,
            Path backupFolder,
            boolean autoBackupBeforeRestore,
            String themeName
    ) {
        this(baseCurrency, displayCurrency, moneyScale, 4, roundingModeName, weekStartDay, backupFolder,
                autoBackupBeforeRestore, themeName, 8 * 60, DEFAULT_PROFILE_ID);
    }

    public static UserSettings defaults() {
        return new UserSettings(
                Currency.getInstance("USD"),
                Currency.getInstance("GBP"),
                2,
                4,
                "HALF_UP",
                DayOfWeek.MONDAY,
                defaultBackupFolder(),
                true,
                "DARK",
                8 * 60,
                DEFAULT_PROFILE_ID
        );
    }

    public static Path defaultBackupFolder() {
        return Path.of(System.getProperty("user.home", "."), ".workhour", "backups");
    }

    public String expectedWorkDurationText() {
        int hours = expectedWorkMinutesPerDay / 60;
        int minutes = expectedWorkMinutesPerDay % 60;
        return "%d:%02d".formatted(hours, minutes);
    }

    public UserSettings withTheme(String themeName) {
        return new UserSettings(baseCurrency, displayCurrency, moneyScale, rateScale, roundingModeName, weekStartDay,
                backupFolder, autoBackupBeforeRestore, themeName, expectedWorkMinutesPerDay, currentProfileId);
    }

    public UserSettings withCurrentProfile(UUID profileId) {
        return new UserSettings(baseCurrency, displayCurrency, moneyScale, rateScale, roundingModeName, weekStartDay,
                backupFolder, autoBackupBeforeRestore, themeName, expectedWorkMinutesPerDay, profileId);
    }

    private static String normalizeRoundingMode(String value) {
        String normalized = value == null || value.isBlank() ? "HALF_UP" : value.trim().toUpperCase();
        Objects.requireNonNull(java.math.RoundingMode.valueOf(normalized), "rounding mode cannot be null");
        return normalized;
    }
}
