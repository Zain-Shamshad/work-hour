package com.workhour.domain.backup;

import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.Objects;

public record DatabaseBackupResult(
        boolean success,
        Path backupPath,
        String message,
        LocalDateTime createdAt
) {
    public DatabaseBackupResult {
        Objects.requireNonNull(backupPath, "backupPath cannot be null");
        message = message == null ? "" : message.trim();
        Objects.requireNonNull(createdAt, "createdAt cannot be null");
    }
}
