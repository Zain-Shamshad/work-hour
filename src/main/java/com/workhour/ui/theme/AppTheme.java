package com.workhour.ui.theme;

public enum AppTheme {
    LIGHT,
    DARK;

    public static AppTheme fromName(String value) {
        if (value == null || value.isBlank()) {
            return LIGHT;
        }
        try {
            return AppTheme.valueOf(value.trim().toUpperCase());
        } catch (IllegalArgumentException exception) {
            return LIGHT;
        }
    }
}
