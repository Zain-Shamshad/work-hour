package com.workhour.application.usecase;

import com.workhour.application.repository.DatabaseBackupRepository;
import com.workhour.domain.backup.DatabaseBackupResult;

import java.nio.file.Path;
import java.util.Objects;

public final class BackupDatabaseUseCase {
    private final DatabaseBackupRepository repository;

    public BackupDatabaseUseCase(DatabaseBackupRepository repository) {
        this.repository = Objects.requireNonNull(repository, "repository cannot be null");
    }

    public DatabaseBackupResult execute(Path backupPath) {
        return repository.createSqlBackup(backupPath);
    }

    public Path defaultBackupFolder() {
        return repository.defaultBackupFolder();
    }

    public String databaseDescription() {
        return repository.databaseDescription();
    }
}
