package com.workhour.application.repository;

import com.workhour.domain.backup.DatabaseBackupResult;
import com.workhour.domain.backup.DatabaseRestoreResult;

import java.nio.file.Path;

public interface DatabaseBackupRepository {
    DatabaseBackupResult createSqlBackup(Path backupPath);
    DatabaseRestoreResult restoreSqlBackup(Path backupPath);
    Path defaultBackupFolder();
    String databaseDescription();
}
