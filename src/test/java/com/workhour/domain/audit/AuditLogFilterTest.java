package com.workhour.domain.audit;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class AuditLogFilterTest {
    @Test
    void capsVeryLargeLimit() {
        AuditLogFilter filter = new AuditLogFilter(" import ", " WORK_ENTRY_SAVED ", null, null, 99999);

        assertEquals("import", filter.searchText());
        assertEquals("WORK_ENTRY_SAVED", filter.eventType());
        assertEquals(5000, filter.limit());
    }

    @Test
    void rejectsInvalidDateRange() {
        assertThrows(IllegalArgumentException.class, () -> new AuditLogFilter(
                "",
                "",
                LocalDate.of(2026, 6, 30),
                LocalDate.of(2026, 6, 1),
                500
        ));
    }
}
