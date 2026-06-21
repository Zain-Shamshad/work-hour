package com.workhour.domain.configuration;

import com.workhour.domain.model.DayType;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class WorkTagTest {
    @Test
    void normalizesPayMultiplierToTwoDecimals() {
        WorkTag tag = new WorkTag(
                UUID.randomUUID(),
                "Double Pay",
                DayType.EXCEPTION_DAY,
                true,
                new BigDecimal("2"),
                "#F44336",
                "",
                true
        );

        assertEquals(new BigDecimal("2.00"), tag.payMultiplier());
    }

    @Test
    void rejectsNegativeMultiplier() {
        assertThrows(IllegalArgumentException.class, () -> new WorkTag(
                UUID.randomUUID(),
                "Broken Tag",
                DayType.CUSTOM_TAGGED_DAY,
                true,
                new BigDecimal("-1.00"),
                "#000000",
                "",
                true
        ));
    }
}
