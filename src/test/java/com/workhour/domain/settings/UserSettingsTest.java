package com.workhour.domain.settings;

import org.junit.jupiter.api.Test;

import java.time.DayOfWeek;
import java.util.Currency;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class UserSettingsTest {
    @Test
    void defaultsUseSafePayrollValues() {
        UserSettings settings = UserSettings.defaults();
        assertEquals(Currency.getInstance("USD"), settings.baseCurrency());
        assertEquals(Currency.getInstance("GBP"), settings.displayCurrency());
        assertEquals(2, settings.moneyScale());
        assertEquals(4, settings.rateScale());
        assertEquals("DARK", settings.themeName());
        assertEquals("HALF_UP", settings.roundingModeName());
        assertEquals(DayOfWeek.MONDAY, settings.weekStartDay());
    }

    @Test
    void invalidMoneyScaleIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> new UserSettings(
                Currency.getInstance("USD"),
                Currency.getInstance("GBP"),
                9,
                4,
                "HALF_UP",
                DayOfWeek.MONDAY,
                null,
                true,
                "LIGHT"
        ));
    }
}
