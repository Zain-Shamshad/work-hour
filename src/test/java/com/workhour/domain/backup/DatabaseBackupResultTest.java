package com.workhour.domain.backup;

import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DatabaseBackupResultTest {
    @Test
    void keepsBackupPathAndMessage() {
        DatabaseBackupResult result = new DatabaseBackupResult(
                true,
                Path.of("backup.sql"),
                " Created ",
                LocalDateTime.of(2026, 6, 21, 10, 0)
        );

        assertTrue(result.success());
        assertEquals(Path.of("backup.sql"), result.backupPath());
        assertEquals("Created", result.message());
    }
}
