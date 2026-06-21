package com.workhour.domain.audit;

import java.time.LocalDateTime;
import java.util.Objects;
import java.util.UUID;

public record AuditLogEntry(
        UUID id,
        String eventType,
        String eventSummary,
        String entityType,
        UUID entityId,
        LocalDateTime createdAt
) {
    public AuditLogEntry {
        Objects.requireNonNull(id, "id cannot be null");
        eventType = requireText(eventType, "eventType");
        eventSummary = requireText(eventSummary, "eventSummary");
        entityType = entityType == null ? "" : entityType.trim();
        Objects.requireNonNull(createdAt, "createdAt cannot be null");
    }

    private static String requireText(String value, String fieldName) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(fieldName + " is required.");
        }
        return value.trim();
    }
}
