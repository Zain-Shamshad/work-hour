package com.workhour.domain.backup;

import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.Objects;

public record DatabaseRestoreResult(
        boolean success,
        Path restoredFrom,
        Path safetyBackupPath,
        String message,
        LocalDateTime restoredAt
) {
    public DatabaseRestoreResult {
        Objects.requireNonNull(restoredFrom, "restoredFrom cannot be null");
        Objects.requireNonNull(safetyBackupPath, "safetyBackupPath cannot be null");
        message = message == null ? "" : message.trim();
        Objects.requireNonNull(restoredAt, "restoredAt cannot be null");
    }
}
