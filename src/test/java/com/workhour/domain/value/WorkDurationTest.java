package com.workhour.domain.value;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class WorkDurationTest {

    @Test
    void parsesDurationGreaterThanTwentyFourHours() {
        WorkDuration duration = WorkDuration.parseHoursMinutes("29:40");

        assertEquals(1780, duration.totalMinutes());
        assertEquals("29:40", duration.toDisplayText());
    }

    @Test
    void rejectsInvalidMinutes() {
        assertThrows(IllegalArgumentException.class, () -> WorkDuration.parseHoursMinutes("10:90"));
    }

    @Test
    void addsDurationsSafely() {
        WorkDuration first = WorkDuration.parseHoursMinutes("11:10");
        WorkDuration second = WorkDuration.parseHoursMinutes("18:30");

        assertEquals("29:40", first.plus(second).toDisplayText());
    }
}
