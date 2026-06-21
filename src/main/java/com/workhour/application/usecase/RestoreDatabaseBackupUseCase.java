package com.workhour.application.usecase;

import com.workhour.application.repository.DatabaseBackupRepository;
import com.workhour.domain.backup.DatabaseRestoreResult;

import java.nio.file.Path;
import java.util.Objects;

public final class RestoreDatabaseBackupUseCase {
    private final DatabaseBackupRepository repository;

    public RestoreDatabaseBackupUseCase(DatabaseBackupRepository repository) {
        this.repository = Objects.requireNonNull(repository, "repository cannot be null");
    }

    public DatabaseRestoreResult execute(Path backupPath) {
        return repository.restoreSqlBackup(backupPath);
    }
}
