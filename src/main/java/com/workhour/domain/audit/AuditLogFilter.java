package com.workhour.domain.audit;

import java.time.LocalDate;

public record AuditLogFilter(
        String searchText,
        String eventType,
        LocalDate fromDate,
        LocalDate toDate,
        int limit
) {
    public AuditLogFilter {
        searchText = searchText == null ? "" : searchText.trim();
        eventType = eventType == null ? "" : eventType.trim();
        if (fromDate != null && toDate != null && fromDate.isAfter(toDate)) {
            throw new IllegalArgumentException("Audit from date cannot be after to date.");
        }
        if (limit <= 0) {
            limit = 500;
        }
        if (limit > 5000) {
            limit = 5000;
        }
    }

    public static AuditLogFilter recent() {
        return new AuditLogFilter("", "", null, null, 500);
    }
}
