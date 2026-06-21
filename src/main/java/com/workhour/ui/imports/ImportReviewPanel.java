package com.workhour.ui.imports;

import com.workhour.application.usecase.ApproveImportBatchUseCase;
import com.workhour.application.usecase.CorrectImportEntryUseCase;
import com.workhour.application.usecase.LoadImportReviewUseCase;
import com.workhour.domain.importing.ImportApprovalResult;
import com.workhour.domain.importing.ImportConflictResolutionStrategy;
import com.workhour.domain.importing.ImportBatchSummary;
import com.workhour.domain.importing.ImportEntryCorrectionCommand;
import com.workhour.domain.importing.ImportEntryCorrectionResult;
import com.workhour.domain.importing.ImportFileReviewRow;
import com.workhour.domain.importing.ImportWorkEntryDraft;
import com.workhour.domain.importing.ImportWorkEntryStatus;
import com.workhour.domain.model.DayType;
import com.workhour.domain.value.WorkDuration;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableCellRenderer;
import javax.swing.table.TableColumn;
import java.awt.*;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.atomic.AtomicBoolean;

public final class ImportReviewPanel extends JPanel {

    private final LoadImportReviewUseCase loadUseCase;
    private final ApproveImportBatchUseCase approveUseCase;
    private final CorrectImportEntryUseCase correctUseCase;

    private final DefaultTableModel batchModel = readOnlyModel("Created", "Status", "Files", "Draft Entries", "Review Entries", "Approved", "Skipped", "Root Folder");
    private final DefaultTableModel fileModel = readOnlyModel("Status", "Decision", "File", "Range", "Entries", "Issues", "Calculated", "Declared");
    private final DefaultTableModel entryModel = readOnlyModel("Date", "Day", "Type", "Duration", "Cumulative", "Status", "Tags", "Raw Line");

    AtomicBoolean batchTableFirstRendering = new AtomicBoolean(true);
    private final JTable batchTable =  new JTable(batchModel){
        @Override
        public Component prepareRenderer(TableCellRenderer renderer, int row, int column) {
            Component component = super.prepareRenderer(renderer, row, column);
            int rendererWidth = component.getPreferredSize().width;
            TableColumn tableColumn = getColumnModel().getColumn(column);
            int gap = batchTableFirstRendering.get() ? 20 : 0;
            batchTableFirstRendering.set(false);
            tableColumn.setPreferredWidth(Math.max(rendererWidth + getIntercellSpacing().width + gap, tableColumn.getPreferredWidth() + gap));
            return component;
        }
    };

    AtomicBoolean fileTableFirstRendering = new AtomicBoolean(true);
    private final JTable fileTable =  new JTable(fileModel){
        @Override
        public Component prepareRenderer(TableCellRenderer renderer, int row, int column) {
            Component component = super.prepareRenderer(renderer, row, column);
            int rendererWidth = component.getPreferredSize().width;
            TableColumn tableColumn = getColumnModel().getColumn(column);
            int gap = fileTableFirstRendering.get() ? 20 : 0;
            fileTableFirstRendering.set(false);
            tableColumn.setPreferredWidth(Math.max(rendererWidth + getIntercellSpacing().width + gap, tableColumn.getPreferredWidth() + gap));
            return component;
        }
    };

    AtomicBoolean entryTableFirstRendering = new AtomicBoolean(true);
    private final JTable entryTable =  new JTable(entryModel){
        @Override
        public Component prepareRenderer(TableCellRenderer renderer, int row, int column) {
            Component component = super.prepareRenderer(renderer, row, column);
            int rendererWidth = component.getPreferredSize().width;
            TableColumn tableColumn = getColumnModel().getColumn(column);
            int gap = entryTableFirstRendering.get() ? 20 : 0;
            entryTableFirstRendering.set(false);
            tableColumn.setPreferredWidth(Math.max(rendererWidth + getIntercellSpacing().width + gap, tableColumn.getPreferredWidth() + gap));
            return component;
        }
    };

    private final JTextArea detailsArea = new JTextArea();
    private final JButton refreshButton = new JButton("Refresh");
    private final JButton correctEntryButton = new JButton("Correct Selected Entry");
    private final JButton approveButton = new JButton("Approve Safe Entries");
    private final JComboBox<ImportConflictResolutionStrategy> conflictStrategyBox = new JComboBox<>(ImportConflictResolutionStrategy.values());

    private List<ImportBatchSummary> batches = List.of();
    private List<ImportFileReviewRow> files = List.of();
    private List<ImportWorkEntryDraft> entries = List.of();

    public ImportReviewPanel(
            LoadImportReviewUseCase loadUseCase,
            ApproveImportBatchUseCase approveUseCase,
            CorrectImportEntryUseCase correctUseCase
    ) {
        super(new BorderLayout(12, 12));
        this.loadUseCase = Objects.requireNonNull(loadUseCase, "loadUseCase cannot be null");
        this.approveUseCase = Objects.requireNonNull(approveUseCase, "approveUseCase cannot be null");
        this.correctUseCase = Objects.requireNonNull(correctUseCase, "correctUseCase cannot be null");
        buildUi();
        loadBatches();
    }

    private void buildUi() {
        setBorder(BorderFactory.createEmptyBorder(18, 18, 18, 18));

        JLabel title = new JLabel("Import Review");
        title.setFont(title.getFont().deriveFont(Font.BOLD, 22f));
        JLabel description = new JLabel("Review import drafts, correct blocked entries, and approve only safe entries into final work entries.");

        JPanel titlePanel = new JPanel(new GridLayout(0, 1, 0, 4));
        titlePanel.add(title);
        titlePanel.add(description);

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        correctEntryButton.setEnabled(false);
        approveButton.setEnabled(false);
        conflictStrategyBox.setSelectedItem(ImportConflictResolutionStrategy.SKIP_EXISTING);
        actions.add(new JLabel("Conflicts:"));
        actions.add(conflictStrategyBox);
        actions.add(refreshButton);
        actions.add(correctEntryButton);
        actions.add(approveButton);

        JPanel header = new JPanel(new BorderLayout(12, 8));
        header.add(titlePanel, BorderLayout.CENTER);
        header.add(actions, BorderLayout.EAST);

        configureTable(batchTable);
        configureTable(fileTable);
        configureTable(entryTable);
        batchTable.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);
        fileTable.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);
        entryTable.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);

        detailsArea.setEditable(false);
        detailsArea.setLineWrap(true);
        detailsArea.setWrapStyleWord(true);
        detailsArea.setText("No import batch selected.");

        JSplitPane topSplit = new JSplitPane(
                JSplitPane.VERTICAL_SPLIT,
                tablePanel("Recent Import Batches", batchTable),
                tablePanel("Files in Selected Batch", fileTable)
        );
        topSplit.setResizeWeight(0.85);

        JSplitPane bottomSplit = new JSplitPane(
                JSplitPane.HORIZONTAL_SPLIT,
                tablePanel("Entries in Selected File", entryTable),
                new JScrollPane(detailsArea)
        );
        bottomSplit.setResizeWeight(0.70);

        JSplitPane mainSplit = new JSplitPane(JSplitPane.VERTICAL_SPLIT, topSplit, bottomSplit);
        mainSplit.setResizeWeight(0.85);

        add(header, BorderLayout.NORTH);
        add(mainSplit, BorderLayout.CENTER);

        refreshButton.addActionListener(event -> loadBatches());
        correctEntryButton.addActionListener(event -> correctSelectedEntry());
        approveButton.addActionListener(event -> approveSelectedBatch());

        batchTable.getSelectionModel().addListSelectionListener(event -> {
            if (!event.getValueIsAdjusting()) {
                loadFilesForSelectedBatch();
            }
        });

        fileTable.getSelectionModel().addListSelectionListener(event -> {
            if (!event.getValueIsAdjusting()) {
                loadEntriesForSelectedFile();
            }
        });

        entryTable.getSelectionModel().addListSelectionListener(event -> {
            if (!event.getValueIsAdjusting()) {
                updateCorrectButtonState();
            }
        });
    }

    private JPanel tablePanel(String title, JTable table) {
        JPanel panel = new JPanel(new BorderLayout(0, 6));
        JLabel label = new JLabel(title);
        label.setFont(label.getFont().deriveFont(Font.BOLD));
        panel.add(label, BorderLayout.NORTH);
        panel.add(new JScrollPane(table), BorderLayout.CENTER);
        return panel;
    }

    private void configureTable(JTable table) {
        table.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setRowHeight(26);
        table.getTableHeader().setReorderingAllowed(false);
    }

    private DefaultTableModel readOnlyModel(String... columns) {
        return new DefaultTableModel(columns, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
    }

    private void loadBatches() {
        loadBatches(-1, -1, -1);
    }

    private void loadBatches(int batch, int file, int entry) {
        refreshButton.setEnabled(false);
        approveButton.setEnabled(false);
        correctEntryButton.setEnabled(false);
        detailsArea.setText("Loading import batches...");

        SwingWorker<List<ImportBatchSummary>, Void> worker = new SwingWorker<>() {
            @Override
            protected List<ImportBatchSummary> doInBackground() {
                return loadUseCase.recentBatches(100);
            }

            @Override
            protected void done() {
                refreshButton.setEnabled(true);
                try {
                    batches = get();
                    renderBatches();
                    clearFilesAndEntries();
                    detailsArea.setText(batches.isEmpty()
                            ? "No import drafts found. Use Folder Import > Preview Import > Save Draft first."
                            : "Select a batch to review its files.");


                    SwingUtilities.invokeLater(()->{
                        try{
                            if(batch == -1)
                                return;
                            batchTable.setRowSelectionInterval(batch, batch);
                            batchTable.repaint();

                            loadFilesForSelectedBatch(file, entry);
                        }catch (Exception ignore){
                            ignore.printStackTrace();
                        }
                    });

                } catch (InterruptedException exception) {
                    Thread.currentThread().interrupt();
                    detailsArea.setText("Loading import batches was interrupted.");
                } catch (ExecutionException exception) {
                    detailsArea.setText("Could not load import batches: " + rootMessage(exception));
                }
            }
        };
        worker.execute();
    }

    private void loadFilesForSelectedBatch() {
        loadFilesForSelectedBatch(-1, -1);
    }

    private void loadFilesForSelectedBatch(int file, int entry) {
        ImportBatchSummary batch = selectedBatch();
        if (batch == null) {
            return;
        }

        approveButton.setEnabled(batch.hasDraftReadyEntries());
        correctEntryButton.setEnabled(false);
        detailsArea.setText(formatBatchDetails(batch) + "\n\nLoading files...");
        clearModel(fileModel);
        clearModel(entryModel);
        entries = List.of();

        SwingWorker<List<ImportFileReviewRow>, Void> worker = new SwingWorker<>() {
            @Override
            protected List<ImportFileReviewRow> doInBackground() {
                return loadUseCase.filesForBatch(batch.batchId());
            }

            @Override
            protected void done() {
                try {
                    files = get();
                    renderFiles();
                    detailsArea.setText(formatBatchDetails(batch));
                    if(file == -1)
                        return;

                    fileTable.setRowSelectionInterval(file, file);
                    fileTable.repaint();
                    loadEntriesForSelectedFile(entry);
                } catch (InterruptedException exception) {
                    Thread.currentThread().interrupt();
                    detailsArea.setText("Loading files was interrupted.");
                } catch (ExecutionException exception) {
                    detailsArea.setText("Could not load files: " + rootMessage(exception));
                }
            }
        };
        worker.execute();
    }

    private void loadEntriesForSelectedFile() {
        loadEntriesForSelectedFile(-1);
    }

    private void loadEntriesForSelectedFile(int entry) {
        ImportFileReviewRow file = selectedFile();
        if (file == null) {
            return;
        }

        correctEntryButton.setEnabled(false);
        detailsArea.setText(formatFileDetails(file) + "\n\nLoading entries...");
        clearModel(entryModel);

        SwingWorker<List<ImportWorkEntryDraft>, Void> worker = new SwingWorker<>() {
            @Override
            protected List<ImportWorkEntryDraft> doInBackground() {
                return loadUseCase.entriesForFile(file.importedFileId());
            }

            @Override
            protected void done() {
                try {
                    entries = get();
                    renderEntries();
                    updateCorrectButtonState();
                    detailsArea.setText(formatFileDetails(file));

                    if(entry == -1)
                        return;
                    entryTable.setRowSelectionInterval(entry, entry);
                    entryTable.repaint();
                } catch (InterruptedException exception) {
                    Thread.currentThread().interrupt();
                    detailsArea.setText("Loading entries was interrupted.");
                } catch (ExecutionException exception) {
                    detailsArea.setText("Could not load entries: " + rootMessage(exception));
                }
            }
        };
        worker.execute();
    }

    private void correctSelectedEntry() {
        ImportWorkEntryDraft entry = selectedEntry();
        if (entry == null) {
            JOptionPane.showMessageDialog(this, "Select a draft entry first.");
            return;
        }
        if (entry.status() == ImportWorkEntryStatus.APPROVED || entry.status() == ImportWorkEntryStatus.SKIPPED_EXISTING) {
            JOptionPane.showMessageDialog(this, "Approved or skipped entries cannot be changed here.");
            return;
        }


        var topRow = batchTable.getSelectedRow();
        var fileRow = fileTable.getSelectedRow();
        var entryRow = entryTable.getSelectedRow();

        Optional<ImportEntryCorrectionCommand> command = showCorrectionDialog(entry);
        if (command.isEmpty()) {
            return;
        }

        refreshButton.setEnabled(false);
        approveButton.setEnabled(false);
        correctEntryButton.setEnabled(false);
        detailsArea.setText("Saving manual correction for " + entry.workDate() + "...");

        SwingWorker<ImportEntryCorrectionResult, Void> worker = new SwingWorker<>() {
            @Override
            protected ImportEntryCorrectionResult doInBackground() {
                return correctUseCase.execute(command.get());
            }

            @Override
            protected void done() {
                refreshButton.setEnabled(true);
                try {
                    ImportEntryCorrectionResult result = get();
                    detailsArea.setText(formatCorrectionResult(result));
                    loadBatches(topRow, fileRow, entryRow);

                } catch (InterruptedException exception) {
                    Thread.currentThread().interrupt();
                    detailsArea.setText("Manual correction was interrupted.");
                } catch (ExecutionException exception) {
                    detailsArea.setText("Manual correction failed. No partial correction was committed: " + rootMessage(exception));
                    updateCorrectButtonState();
                    ImportBatchSummary batch = selectedBatch();
                    approveButton.setEnabled(batch != null && batch.hasDraftReadyEntries());
                }
            }
        };
        worker.execute();
    }

    private Optional<ImportEntryCorrectionCommand> showCorrectionDialog(ImportWorkEntryDraft entry) {
        JTextField dateField = new JTextField(entry.workDate().toString(), 14);
        JComboBox<DayType> dayTypeBox = new JComboBox<>(DayType.values());
        dayTypeBox.setSelectedItem(entry.dayType());
        JTextField durationField = new JTextField(entry.dailyDuration().toDisplayText(), 10);
        JTextField cumulativeField = new JTextField(entry.cumulativeDuration().map(WorkDuration::toDisplayText).orElse(""), 10);
        JTextField tagsField = new JTextField(entry.tags(), 30);
        JTextArea notesArea = new JTextArea(entry.notes(), 4, 30);
        JTextArea rawLineArea = new JTextArea(entry.rawLine(), 4, 30);

        JPanel form = new JPanel(new GridBagLayout());
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(4, 4, 4, 4);
        gbc.anchor = GridBagConstraints.WEST;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.weightx = 1;

        addFormRow(form, gbc, 0, "Work date (yyyy-MM-dd)", dateField);
        addFormRow(form, gbc, 1, "Day type", dayTypeBox);
        addFormRow(form, gbc, 2, "Daily duration (H:mm)", durationField);
        addFormRow(form, gbc, 3, "Cumulative total (optional)", cumulativeField);
        addFormRow(form, gbc, 4, "Tags", tagsField);
        addFormRow(form, gbc, 5, "Notes", new JScrollPane(notesArea));
        addFormRow(form, gbc, 6, "Raw imported line", new JScrollPane(rawLineArea));

        int result = JOptionPane.showConfirmDialog(
                this,
                form,
                "Correct Import Draft Entry",
                JOptionPane.OK_CANCEL_OPTION,
                JOptionPane.PLAIN_MESSAGE
        );
        if (result != JOptionPane.OK_OPTION) {
            return Optional.empty();
        }

        try {
            LocalDate correctedDate = LocalDate.parse(dateField.getText().strip());
            WorkDuration dailyDuration = WorkDuration.parseHoursMinutes(durationField.getText().strip());
            Optional<WorkDuration> cumulativeDuration = cumulativeField.getText().isBlank()
                    ? Optional.empty()
                    : Optional.of(WorkDuration.parseHoursMinutes(cumulativeField.getText().strip()));

            return Optional.of(new ImportEntryCorrectionCommand(
                    entry.draftEntryId(),
                    correctedDate,
                    (DayType) dayTypeBox.getSelectedItem(),
                    dailyDuration,
                    cumulativeDuration,
                    tagsField.getText(),
                    notesArea.getText(),
                    rawLineArea.getText()
            ));
        } catch (DateTimeParseException exception) {
            JOptionPane.showMessageDialog(this, "Invalid date. Use yyyy-MM-dd, for example 2026-06-15.");
            return Optional.empty();
        } catch (IllegalArgumentException exception) {
            JOptionPane.showMessageDialog(this, "Invalid correction: " + exception.getMessage());
            return Optional.empty();
        }
    }

    private void addFormRow(JPanel form, GridBagConstraints gbc, int row, String label, java.awt.Component component) {
        gbc.gridx = 0;
        gbc.gridy = row;
        gbc.weightx = 0;
        form.add(new JLabel(label), gbc);

        gbc.gridx = 1;
        gbc.gridy = row;
        gbc.weightx = 1;
        form.add(component, gbc);
    }

    private void approveSelectedBatch() {
        ImportBatchSummary batch = selectedBatch();
        if (batch == null) {
            JOptionPane.showMessageDialog(this, "Select an import batch first.");
            return;
        }
        if (!batch.hasDraftReadyEntries()) {
            JOptionPane.showMessageDialog(this, "This batch has no draft-ready entries to approve.");
            return;
        }

        ImportConflictResolutionStrategy selectedStrategy = (ImportConflictResolutionStrategy) conflictStrategyBox.getSelectedItem();
        if (selectedStrategy == null) {
            selectedStrategy = ImportConflictResolutionStrategy.SKIP_EXISTING;
        }
        final ImportConflictResolutionStrategy conflictStrategy = selectedStrategy;

        int confirm = JOptionPane.showConfirmDialog(
                this,
                "Approve " + batch.draftReadyEntries() + " draft-ready entries?\n"
                        + "Conflict strategy: " + conflictStrategy.displayName() + "\n"
                        + conflictStrategy.description() + "\n"
                        + "Review-blocked entries will remain blocked.",
                "Approve Safe Entries",
                JOptionPane.YES_NO_OPTION,
                JOptionPane.WARNING_MESSAGE
        );
        if (confirm != JOptionPane.YES_OPTION) {
            return;
        }

        approveButton.setEnabled(false);
        refreshButton.setEnabled(false);
        correctEntryButton.setEnabled(false);
        detailsArea.setText("Approving safe entries for batch " + batch.batchId()
                + " using strategy " + conflictStrategy.displayName() + "...");

        SwingWorker<ImportApprovalResult, Void> worker = new SwingWorker<>() {
            @Override
            protected ImportApprovalResult doInBackground() {
                return approveUseCase.approveSafeEntries(batch.batchId(), conflictStrategy);
            }

            @Override
            protected void done() {
                refreshButton.setEnabled(true);
                try {
                    ImportApprovalResult result = get();
                    detailsArea.setText(formatApprovalResult(result));
                    loadBatches();
                } catch (InterruptedException exception) {
                    Thread.currentThread().interrupt();
                    detailsArea.setText("Approval was interrupted.");
                } catch (ExecutionException exception) {
                    approveButton.setEnabled(true);
                    detailsArea.setText("Approval failed. No partial approval was committed: " + rootMessage(exception));
                    updateCorrectButtonState();
                }
            }
        };
        worker.execute();
    }

    private void renderBatches() {
        clearModel(batchModel);
        for (ImportBatchSummary batch : batches) {
            batchModel.addRow(new Object[]{
                    batch.createdAt(),
                    batch.status(),
                    batch.totalFiles(),
                    batch.draftReadyEntries(),
                    batch.reviewBlockedEntries(),
                    batch.approvedEntries(),
                    batch.skippedExistingEntries(),
                    batch.rootFolder()
            });
        }
    }

    private void renderFiles() {
        clearModel(fileModel);
        for (ImportFileReviewRow file : files) {
            fileModel.addRow(new Object[]{
                    file.parserStatus(),
                    file.draftDecision(),
                    file.sourceFileName(),
                    file.dateRangeText(),
                    file.entryCount(),
                    file.issueCount(),
                    file.calculatedTotal(),
                    file.declaredTotal().map(Object::toString).orElse("-")
            });
        }
    }

    private void renderEntries() {
        clearModel(entryModel);
        for (ImportWorkEntryDraft entry : entries) {
            entryModel.addRow(new Object[]{
                    entry.workDate(),
                    entry.dayOfWeek(),
                    entry.dayType(),
                    entry.dailyDuration(),
                    entry.cumulativeDuration().map(Object::toString).orElse("-"),
                    entry.status(),
                    entry.tags(),
                    entry.rawLine()
            });
        }
    }

    private ImportBatchSummary selectedBatch() {
        int row = batchTable.getSelectedRow();
        if (row < 0 || row >= batches.size()) {
            approveButton.setEnabled(false);
            return null;
        }
        int modelRow = batchTable.convertRowIndexToModel(row);
        return batches.get(modelRow);
    }

    private ImportFileReviewRow selectedFile() {
        int row = fileTable.getSelectedRow();
        if (row < 0 || row >= files.size()) {
            return null;
        }
        int modelRow = fileTable.convertRowIndexToModel(row);
        return files.get(modelRow);
    }

    private ImportWorkEntryDraft selectedEntry() {
        int row = entryTable.getSelectedRow();
        if (row < 0 || row >= entries.size()) {
            return null;
        }
        int modelRow = entryTable.convertRowIndexToModel(row);
        return entries.get(modelRow);
    }

    private void updateCorrectButtonState() {
        ImportWorkEntryDraft entry = selectedEntry();
        correctEntryButton.setEnabled(entry != null
                && entry.status() != ImportWorkEntryStatus.APPROVED
                && entry.status() != ImportWorkEntryStatus.SKIPPED_EXISTING);
    }

    private String formatBatchDetails(ImportBatchSummary batch) {
        return "Batch ID: " + batch.batchId() + "\n"
                + "Status: " + batch.status() + "\n"
                + "Created: " + batch.createdAt() + "\n"
                + "Root folder: " + batch.rootFolder() + "\n"
                + "Files: " + batch.totalFiles() + " total, "
                + batch.draftReadyFiles() + " draft-ready, "
                + batch.reviewBlockedFiles() + " review-blocked\n"
                + "Entries: " + batch.totalEntries() + " parsed, "
                + batch.draftReadyEntries() + " draft-ready, "
                + batch.reviewBlockedEntries() + " review-blocked, "
                + batch.approvedEntries() + " approved, "
                + batch.skippedExistingEntries() + " skipped existing\n\n"
                + "Correction rule: blocked entries can be manually corrected and moved back to DRAFT_READY.\n"
                + "Approval rule: only DRAFT_READY entries are processed. Existing work_date conflicts follow the selected conflict strategy.";
    }

    private String formatFileDetails(ImportFileReviewRow file) {
        return "File ID: " + file.importedFileId() + "\n"
                + "File: " + file.sourceFileName() + "\n"
                + "Path: " + file.sourcePath() + "\n"
                + "Parser status: " + file.parserStatus() + "\n"
                + "Draft decision: " + file.draftDecision() + "\n"
                + "Date range: " + file.dateRangeText() + "\n"
                + "Calculated total: " + file.calculatedTotal() + "\n"
                + "Declared total: " + file.declaredTotal().map(Object::toString).orElse("-") + "\n"
                + "Entries: " + file.entryCount() + "\n"
                + "Issues: " + file.issueCount() + "\n\n"
                + "Select an entry below to inspect or correct the normalized date, duration, day type, tags, and raw imported line.";
    }

    private String formatApprovalResult(ImportApprovalResult result) {
        return "Approval finished.\n"
                + "Batch ID: " + result.batchId() + "\n"
                + "New status: " + result.batchStatus() + "\n"
                + "Conflict strategy: " + result.conflictStrategy().displayName() + "\n"
                + "Approved new entries: " + result.approvedEntries() + "\n"
                + "Skipped existing conflicts: " + result.skippedExistingEntries() + "\n"
                + "Replaced existing conflicts: " + result.replacedExistingEntries() + "\n"
                + "Merged-tag conflicts: " + result.mergedTagEntries() + "\n"
                + "Kept-both version conflicts: " + result.keptBothEntries() + "\n"
                + "Held for user decision: " + result.heldForUserDecisionEntries() + "\n"
                + "Still blocked for review: " + result.blockedReviewEntries() + "\n"
                + "Remaining draft-ready entries: " + result.remainingDraftEntries();
    }

    private String formatCorrectionResult(ImportEntryCorrectionResult result) {
        return "Manual correction saved.\n"
                + "Draft entry ID: " + result.draftEntryId() + "\n"
                + "Corrected date: " + result.correctedWorkDate() + "\n"
                + "New status: " + result.newStatus() + "\n"
                + "Remaining blocked entries in file: " + result.remainingReviewBlockedEntriesInFile() + "\n"
                + "Remaining blocked entries in batch: " + result.remainingReviewBlockedEntriesInBatch() + "\n\n"
                + "The corrected entry is now eligible for Approve Safe Entries.";
    }

    private void clearFilesAndEntries() {
        files = List.of();
        entries = List.of();
        clearModel(fileModel);
        clearModel(entryModel);
        correctEntryButton.setEnabled(false);
    }

    private void clearModel(DefaultTableModel model) {
        model.setRowCount(0);
    }

    private String rootMessage(ExecutionException exception) {
        Throwable cause = exception.getCause();
        return cause == null ? exception.getMessage() : cause.getMessage();
    }
}
