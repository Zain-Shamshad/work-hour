package com.workhour.domain.attachment;

import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Objects;
import java.util.UUID;

public record RecordAttachment(
        UUID id,
        UUID profileId,
        String periodType,
        LocalDate periodStart,
        LocalDate periodEnd,
        String documentType,
        Path filePath,
        String description,
        LocalDateTime createdAt
) {
    public RecordAttachment {
        id = id == null ? UUID.randomUUID() : id;
        Objects.requireNonNull(profileId, "profileId cannot be null");
        periodType = normalizeRequired(periodType, "Period type");
        Objects.requireNonNull(periodStart, "periodStart cannot be null");
        Objects.requireNonNull(periodEnd, "periodEnd cannot be null");
        if (periodEnd.isBefore(periodStart)) {
            throw new IllegalArgumentException("Attachment period end cannot be before period start.");
        }
        documentType = normalizeRequired(documentType, "Document type");
        Objects.requireNonNull(filePath, "filePath cannot be null");
        filePath = filePath.toAbsolutePath().normalize();
        description = description == null ? "" : description.strip();
        createdAt = createdAt == null ? LocalDateTime.now() : createdAt;
    }

    private static String normalizeRequired(String value, String label) {
        String clean = value == null ? "" : value.strip();
        if (clean.isBlank()) {
            throw new IllegalArgumentException(label + " is required.");
        }
        return clean;
    }
}
