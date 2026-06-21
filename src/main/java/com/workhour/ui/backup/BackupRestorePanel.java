package com.workhour.ui.backup;

import com.workhour.application.usecase.BackupDatabaseUseCase;
import com.workhour.application.usecase.RestoreDatabaseBackupUseCase;
import com.workhour.application.usecase.LoadUserSettingsUseCase;
import com.workhour.domain.backup.DatabaseBackupResult;
import com.workhour.domain.backup.DatabaseRestoreResult;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingWorker;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.Font;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Objects;
import java.util.concurrent.ExecutionException;

public final class BackupRestorePanel extends JPanel {
    private static final DateTimeFormatter FILE_TIMESTAMP = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss");

    private final BackupDatabaseUseCase backupDatabaseUseCase;
    private final RestoreDatabaseBackupUseCase restoreDatabaseBackupUseCase;
    private final LoadUserSettingsUseCase loadUserSettingsUseCase;
    private final JTextField backupPathField = new JTextField(54);
    private final JTextArea output = new JTextArea();

    public BackupRestorePanel(BackupDatabaseUseCase backupDatabaseUseCase, RestoreDatabaseBackupUseCase restoreDatabaseBackupUseCase) {
        this(backupDatabaseUseCase, restoreDatabaseBackupUseCase, null);
    }

    public BackupRestorePanel(BackupDatabaseUseCase backupDatabaseUseCase, RestoreDatabaseBackupUseCase restoreDatabaseBackupUseCase, LoadUserSettingsUseCase loadUserSettingsUseCase) {
        this.backupDatabaseUseCase = Objects.requireNonNull(backupDatabaseUseCase, "backupDatabaseUseCase cannot be null");
        this.restoreDatabaseBackupUseCase = Objects.requireNonNull(restoreDatabaseBackupUseCase, "restoreDatabaseBackupUseCase cannot be null");
        this.loadUserSettingsUseCase = loadUserSettingsUseCase;
        buildLayout();
        fillDefaultBackupPath();
    }

    private void buildLayout() {
        setLayout(new BorderLayout(12, 12));
        setBorder(BorderFactory.createEmptyBorder(18, 18, 18, 18));

        JLabel title = new JLabel("Backup / Restore");
        title.setFont(title.getFont().deriveFont(Font.BOLD, 22f));
        JLabel help = new JLabel("Create portable SQL backups and restore them when needed. Restore creates a pre-restore safety backup automatically.");

        JButton chooseSaveButton = new JButton("Choose Backup Location");
        JButton backupButton = new JButton("Create SQL Backup");
        JButton chooseRestoreButton = new JButton("Choose Backup To Restore");
        JButton restoreButton = new JButton("Restore SQL Backup");
        JButton resetPathButton = new JButton("Default Path");

        chooseSaveButton.addActionListener(event -> chooseBackupLocation());
        backupButton.addActionListener(event -> createBackup(backupButton));
        chooseRestoreButton.addActionListener(event -> chooseRestoreFile());
        restoreButton.addActionListener(event -> restoreBackup(restoreButton));
        resetPathButton.addActionListener(event -> fillDefaultBackupPath());

        JPanel pathPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        pathPanel.add(new JLabel("SQL File"));
        pathPanel.add(backupPathField);
        pathPanel.add(chooseSaveButton);
        pathPanel.add(chooseRestoreButton);
        pathPanel.add(resetPathButton);

        JPanel actionPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        actionPanel.add(backupButton);
        actionPanel.add(restoreButton);

        JPanel header = new JPanel(new BorderLayout(8, 8));
        header.add(title, BorderLayout.NORTH);
        header.add(help, BorderLayout.CENTER);

        JPanel controls = new JPanel(new BorderLayout(4, 4));
        controls.add(pathPanel, BorderLayout.NORTH);
        controls.add(actionPanel, BorderLayout.SOUTH);
        header.add(controls, BorderLayout.SOUTH);

        output.setEditable(false);
        output.setLineWrap(true);
        output.setWrapStyleWord(true);
        output.setText("Database: " + backupDatabaseUseCase.databaseDescription() + "\n\nUse backups before large imports, manual corrections, rate/currency changes, or restoring older data.");

        add(header, BorderLayout.NORTH);
        add(new JScrollPane(output), BorderLayout.CENTER);
    }

    private void fillDefaultBackupPath() {
        Path defaultPath = preferredBackupFolder()
                .resolve("workhour-backup-" + FILE_TIMESTAMP.format(LocalDateTime.now()) + ".sql");
        backupPathField.setText(defaultPath.toString());
    }


    private Path preferredBackupFolder() {
        if (loadUserSettingsUseCase != null) {
            try {
                return loadUserSettingsUseCase.execute().backupFolder();
            } catch (Exception ignored) {
                // Fall back to database default below.
            }
        }
        return backupDatabaseUseCase.defaultBackupFolder();
    }

    private void chooseBackupLocation() {
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("Choose SQL Backup Location");
        chooser.setSelectedFile(new java.io.File(backupPathField.getText().isBlank() ? "workhour-backup.sql" : backupPathField.getText()));
        int result = chooser.showSaveDialog(this);
        if (result == JFileChooser.APPROVE_OPTION) {
            backupPathField.setText(chooser.getSelectedFile().toPath().toString());
        }
    }

    private void chooseRestoreFile() {
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("Choose WorkHour SQL Backup To Restore");
        int result = chooser.showOpenDialog(this);
        if (result == JFileChooser.APPROVE_OPTION) {
            backupPathField.setText(chooser.getSelectedFile().toPath().toString());
        }
    }

    private Path selectedPath() {
        if (backupPathField.getText().trim().isBlank()) {
            throw new IllegalArgumentException("Select a backup file path first.");
        }
        return Path.of(backupPathField.getText().trim());
    }

    private void createBackup(JButton button) {
        Path path;
        try {
            path = selectedPath();
        } catch (Exception exception) {
            JOptionPane.showMessageDialog(this, exception.getMessage(), "Backup path error", JOptionPane.ERROR_MESSAGE);
            return;
        }

        button.setEnabled(false);
        output.append("\n\nCreating SQL backup...\n");
        SwingWorker<DatabaseBackupResult, Void> worker = new SwingWorker<>() {
            @Override
            protected DatabaseBackupResult doInBackground() {
                return backupDatabaseUseCase.execute(path);
            }

            @Override
            protected void done() {
                button.setEnabled(true);
                try {
                    DatabaseBackupResult result = get();
                    output.append("Backup created: " + result.backupPath() + "\n");
                    output.append(result.message() + "\n");
                } catch (InterruptedException exception) {
                    Thread.currentThread().interrupt();
                    output.append("Backup was interrupted.\n");
                } catch (ExecutionException exception) {
                    output.append("Backup failed: " + exception.getCause().getMessage() + "\n");
                }
            }
        };
        worker.execute();
    }

    private void restoreBackup(JButton button) {
        Path path;
        try {
            path = selectedPath();
        } catch (Exception exception) {
            JOptionPane.showMessageDialog(this, exception.getMessage(), "Restore path error", JOptionPane.ERROR_MESSAGE);
            return;
        }

        int confirm = JOptionPane.showConfirmDialog(
                this,
                "Restore will replace the current WorkHour database with the selected SQL backup.\n" +
                        "A pre-restore safety backup will be created automatically first.\n\n" +
                        "Continue?",
                "Confirm Database Restore",
                JOptionPane.YES_NO_OPTION,
                JOptionPane.WARNING_MESSAGE
        );
        if (confirm != JOptionPane.YES_OPTION) {
            return;
        }

        button.setEnabled(false);
        output.append("\n\nRestoring database from " + path + "...\n");
        SwingWorker<DatabaseRestoreResult, Void> worker = new SwingWorker<>() {
            @Override
            protected DatabaseRestoreResult doInBackground() {
                return restoreDatabaseBackupUseCase.execute(path);
            }

            @Override
            protected void done() {
                button.setEnabled(true);
                try {
                    DatabaseRestoreResult result = get();
                    output.append("Restore completed from: " + result.restoredFrom() + "\n");
                    output.append("Safety backup: " + result.safetyBackupPath() + "\n");
                    output.append(result.message() + "\n");
                    JOptionPane.showMessageDialog(BackupRestorePanel.this, "Restore completed. Re-open screens to refresh loaded data.");
                } catch (InterruptedException exception) {
                    Thread.currentThread().interrupt();
                    output.append("Restore was interrupted.\n");
                } catch (ExecutionException exception) {
                    output.append("Restore failed: " + exception.getCause().getMessage() + "\n");
                }
            }
        };
        worker.execute();
    }
}
