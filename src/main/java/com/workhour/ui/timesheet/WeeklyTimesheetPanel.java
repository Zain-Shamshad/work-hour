package com.workhour.ui.timesheet;

import com.workhour.application.timesheet.SaveWeeklyEntryCommand;
import com.workhour.application.timesheet.SaveWeeklyEntryResult;
import com.workhour.application.timesheet.WeeklyTimesheet;
import com.workhour.application.timesheet.WeeklyTimesheetRow;
import com.workhour.application.usecase.LoadWeeklyTimesheetUseCase;
import com.workhour.application.usecase.SaveWeeklyEntryUseCase;
import com.workhour.domain.model.DayType;
import com.workhour.domain.validation.ValidationIssue;
import com.workhour.ui.export.CsvExportSupport;
import com.workhour.ui.export.ReportExportSupport;

import com.workhour.ui.table.TableSupport;

import javax.swing.BorderFactory;
import javax.swing.DefaultCellEditor;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.ListSelectionModel;
import javax.swing.SwingWorker;
import javax.swing.table.AbstractTableModel;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.Font;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ExecutionException;

public final class WeeklyTimesheetPanel extends JPanel {

    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private final LoadWeeklyTimesheetUseCase loadWeeklyTimesheetUseCase;
    private final SaveWeeklyEntryUseCase saveWeeklyEntryUseCase;
    private final WeeklyTimesheetTableModel tableModel = new WeeklyTimesheetTableModel();
    private final JTable table = new JTable(tableModel);
    private final JLabel weekLabel = new JLabel();
    private final JLabel summaryLabel = new JLabel(" ");
    private final JTextArea issueArea = new JTextArea(6, 40);

    private LocalDate selectedWeekDate = LocalDate.now();
    private WeeklyTimesheet currentTimesheet;

    public WeeklyTimesheetPanel(
            LoadWeeklyTimesheetUseCase loadWeeklyTimesheetUseCase,
            SaveWeeklyEntryUseCase saveWeeklyEntryUseCase
    ) {
        this.loadWeeklyTimesheetUseCase = Objects.requireNonNull(loadWeeklyTimesheetUseCase, "loadWeeklyTimesheetUseCase cannot be null");
        this.saveWeeklyEntryUseCase = Objects.requireNonNull(saveWeeklyEntryUseCase, "saveWeeklyEntryUseCase cannot be null");
        buildLayout();
        reloadWeek();
    }

    private void buildLayout() {
        setLayout(new BorderLayout(12, 12));
        setBorder(BorderFactory.createEmptyBorder(18, 18, 18, 18));

        add(buildHeader(), BorderLayout.NORTH);
        add(buildTablePanel(), BorderLayout.CENTER);
        add(buildFooter(), BorderLayout.SOUTH);
    }

    private JPanel buildHeader() {
        JPanel header = new JPanel(new BorderLayout(12, 8));

        JLabel title = new JLabel("Weekly Timesheet");
        title.setFont(title.getFont().deriveFont(Font.BOLD, 22f));

        JButton previousButton = new JButton("Previous Week");
        JButton thisWeekButton = new JButton("This Week");
        JButton nextButton = new JButton("Next Week");
        JButton reloadButton = new JButton("Reload");
        JButton saveButton = new JButton("Save Selected Row");
        JButton exportCsvButton = new JButton("Export CSV");
        JButton printableButton = new JButton("Printable Report");

        previousButton.addActionListener(event -> {
            selectedWeekDate = selectedWeekDate.minusWeeks(1);
            reloadWeek();
        });
        thisWeekButton.addActionListener(event -> {
            selectedWeekDate = LocalDate.now();
            reloadWeek();
        });
        nextButton.addActionListener(event -> {
            selectedWeekDate = selectedWeekDate.plusWeeks(1);
            reloadWeek();
        });
        reloadButton.addActionListener(event -> reloadWeek());
        saveButton.addActionListener(event -> saveSelectedRow(saveButton));
        exportCsvButton.addActionListener(event -> exportCsv());
        printableButton.addActionListener(event -> savePrintableReport());

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        actions.add(previousButton);
        actions.add(thisWeekButton);
        actions.add(nextButton);
        actions.add(reloadButton);
        actions.add(saveButton);
        actions.add(exportCsvButton);
        actions.add(printableButton);

        JPanel textPanel = new JPanel(new BorderLayout(4, 4));
        textPanel.add(title, BorderLayout.NORTH);
        textPanel.add(weekLabel, BorderLayout.CENTER);

        header.add(textPanel, BorderLayout.CENTER);
        header.add(actions, BorderLayout.EAST);
        return header;
    }

    private JPanel buildTablePanel() {
        JPanel panel = new JPanel(new BorderLayout(8, 8));

        TableSupport.configureStandardTable(table);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setAutoCreateRowSorter(true);
        table.getColumnModel().getColumn(3).setCellEditor(new DefaultCellEditor(new JComboBox<>(DayType.values())));
        table.getColumnModel().getColumn(0).setPreferredWidth(90);
        table.getColumnModel().getColumn(1).setPreferredWidth(110);
        table.getColumnModel().getColumn(2).setPreferredWidth(110);
        table.getColumnModel().getColumn(3).setPreferredWidth(160);
        table.getColumnModel().getColumn(4).setPreferredWidth(90);
        table.getColumnModel().getColumn(5).setPreferredWidth(180);
        table.getColumnModel().getColumn(6).setPreferredWidth(260);
        table.getColumnModel().getColumn(7).setPreferredWidth(100);

        JLabel hint = new JLabel("Duration format supports totals over 24 hours, for example 29:40, 35:15, or 120:00.");
        panel.add(hint, BorderLayout.NORTH);
        panel.add(new JScrollPane(table), BorderLayout.CENTER);
        return panel;
    }

    private JPanel buildFooter() {
        JPanel footer = new JPanel(new BorderLayout(8, 8));
        issueArea.setEditable(false);
        issueArea.setLineWrap(true);
        issueArea.setWrapStyleWord(true);
        issueArea.setText("Select a row, edit day type/duration/tags/notes, then click Save Selected Row. Imported approved records can be corrected here safely.");

        footer.add(summaryLabel, BorderLayout.NORTH);
        footer.add(new JScrollPane(issueArea), BorderLayout.CENTER);
        return footer;
    }


    private void exportCsv() {
        CsvExportSupport.exportTable(this, table, "workhour-weekly-timesheet-" + selectedWeekDate + ".csv");
    }

    private void savePrintableReport() {
        if (currentTimesheet == null) {
            JOptionPane.showMessageDialog(this, "Load a weekly timesheet before saving a printable report.");
            return;
        }
        StringBuilder builder = new StringBuilder();
        builder.append("Week: ").append(currentTimesheet.weekStart()).append(" to ").append(currentTimesheet.weekEnd()).append('\n');
        builder.append(currentTimesheet.summary().displayText()).append("\n\n");
        builder.append(String.format("%-10s %-12s %-22s %-10s %-28s %s%n", "Day", "Date", "Day Type", "Hours", "Tags", "Notes"));
        builder.append("----------------------------------------------------------------------------------------------------\n");
        for (WeeklyTimesheetRow row : currentTimesheet.rows()) {
            builder.append(String.format("%-10s %-12s %-22s %-10s %-28s %s%n",
                    row.dayOfWeek(),
                    row.workDate(),
                    row.dayType().name(),
                    row.duration().toDisplayText(),
                    row.tags(),
                    row.notes()));
        }
        ReportExportSupport.saveTextReport(this,
                "Weekly Timesheet " + currentTimesheet.weekStart() + " to " + currentTimesheet.weekEnd(),
                builder.toString(),
                "workhour-weekly-timesheet-" + currentTimesheet.weekStart() + ".txt");
    }

    private void reloadWeek() {
        issueArea.setText("Loading weekly timesheet...");

        SwingWorker<WeeklyTimesheet, Void> worker = new SwingWorker<>() {
            @Override
            protected WeeklyTimesheet doInBackground() {
                return loadWeeklyTimesheetUseCase.execute(selectedWeekDate);
            }

            @Override
            protected void done() {
                try {
                    WeeklyTimesheet timesheet = get();
                    currentTimesheet = timesheet;
                    tableModel.setRows(timesheet.rows());
                    weekLabel.setText("Week: " + timesheet.weekStart().format(DATE_FORMATTER) + " to " + timesheet.weekEnd().format(DATE_FORMATTER));
                    summaryLabel.setText(timesheet.summary().displayText());
                    issueArea.setText("Loaded " + timesheet.rows().size() + " day rows. Existing entries are marked as Existing; blank rows are safe drafts until saved.");
                } catch (InterruptedException exception) {
                    Thread.currentThread().interrupt();
                    issueArea.setText("Weekly timesheet loading was interrupted.");
                } catch (ExecutionException exception) {
                    issueArea.setText("Weekly timesheet loading failed: " + exception.getCause().getMessage());
                }
            }
        };
        worker.execute();
    }

    private void saveSelectedRow(JButton saveButton) {
        if (table.isEditing()) {
            table.getCellEditor().stopCellEditing();
        }

        int viewRow = table.getSelectedRow();
        if (viewRow < 0) {
            JOptionPane.showMessageDialog(this, "Select a row to save.");
            return;
        }

        int modelRow = table.convertRowIndexToModel(viewRow);
        EditableWeeklyRow row = tableModel.rowAt(modelRow);
        SaveWeeklyEntryCommand command = new SaveWeeklyEntryCommand(
                row.entryId(),
                row.workDate(),
                row.dayType(),
                row.durationText(),
                row.tags(),
                row.notes()
        );

        saveButton.setEnabled(false);
        issueArea.setText("Saving selected row...");

        SwingWorker<SaveWeeklyEntryResult, Void> worker = new SwingWorker<>() {
            @Override
            protected SaveWeeklyEntryResult doInBackground() {
                return saveWeeklyEntryUseCase.execute(command);
            }

            @Override
            protected void done() {
                saveButton.setEnabled(true);
                try {
                    SaveWeeklyEntryResult result = get();
                    issueArea.setText(formatSaveResult(result));
                    if (result.saved()) {
                        reloadWeek();
                    }
                } catch (InterruptedException exception) {
                    Thread.currentThread().interrupt();
                    issueArea.setText("Saving was interrupted.");
                } catch (ExecutionException exception) {
                    issueArea.setText("Saving failed: " + exception.getCause().getMessage());
                }
            }
        };
        worker.execute();
    }

    private String formatSaveResult(SaveWeeklyEntryResult result) {
        StringBuilder builder = new StringBuilder();
        builder.append(result.saved() ? "Saved weekly entry." : "Entry was not saved.").append('\n');
        result.entryId().ifPresent(id -> builder.append("Entry ID: ").append(id).append('\n'));
        if (result.validationResult().issues().isEmpty()) {
            builder.append("Validation: clean.");
            return builder.toString();
        }
        builder.append("Validation issues:\n");
        for (ValidationIssue issue : result.validationResult().issues()) {
            builder.append("- [").append(issue.severity()).append("] ")
                    .append(issue.code()).append(" at ")
                    .append(issue.field()).append(": ")
                    .append(issue.message()).append('\n');
        }
        return builder.toString();
    }

    private static final class WeeklyTimesheetTableModel extends AbstractTableModel {

        private static final String[] COLUMNS = {
                "Status", "Day", "Date", "Day Type", "Duration", "Tags", "Notes", "Entry ID"
        };

        private final List<EditableWeeklyRow> rows = new ArrayList<>();

        void setRows(List<WeeklyTimesheetRow> sourceRows) {
            rows.clear();
            for (WeeklyTimesheetRow row : sourceRows) {
                rows.add(EditableWeeklyRow.from(row));
            }
            fireTableDataChanged();
        }

        EditableWeeklyRow rowAt(int index) {
            return rows.get(index);
        }

        @Override
        public int getRowCount() {
            return rows.size();
        }

        @Override
        public int getColumnCount() {
            return COLUMNS.length;
        }

        @Override
        public String getColumnName(int column) {
            return COLUMNS[column];
        }

        @Override
        public Class<?> getColumnClass(int columnIndex) {
            if (columnIndex == 3) {
                return DayType.class;
            }
            return String.class;
        }

        @Override
        public boolean isCellEditable(int rowIndex, int columnIndex) {
            return columnIndex == 3 || columnIndex == 4 || columnIndex == 5 || columnIndex == 6;
        }

        @Override
        public Object getValueAt(int rowIndex, int columnIndex) {
            EditableWeeklyRow row = rows.get(rowIndex);
            return switch (columnIndex) {
                case 0 -> row.existingEntry() ? "Existing" : "New";
                case 1 -> row.dayOfWeek().name();
                case 2 -> row.workDate().format(DATE_FORMATTER);
                case 3 -> row.dayType();
                case 4 -> row.durationText();
                case 5 -> row.tags();
                case 6 -> row.notes();
                case 7 -> row.entryId().map(UUID::toString).orElse("");
                default -> "";
            };
        }

        @Override
        public void setValueAt(Object value, int rowIndex, int columnIndex) {
            EditableWeeklyRow row = rows.get(rowIndex);
            String textValue = value == null ? "" : value.toString();
            switch (columnIndex) {
                case 3 -> row.setDayType(value instanceof DayType dayType ? dayType : DayType.valueOf(textValue));
                case 4 -> row.setDurationText(textValue);
                case 5 -> row.setTags(textValue);
                case 6 -> row.setNotes(textValue);
                default -> {
                }
            }
            fireTableRowsUpdated(rowIndex, rowIndex);
        }
    }

    private static final class EditableWeeklyRow {

        private final Optional<UUID> entryId;
        private final DayOfWeek dayOfWeek;
        private final LocalDate workDate;
        private final boolean existingEntry;
        private DayType dayType;
        private String durationText;
        private String tags;
        private String notes;

        private EditableWeeklyRow(
                Optional<UUID> entryId,
                DayOfWeek dayOfWeek,
                LocalDate workDate,
                DayType dayType,
                String durationText,
                String tags,
                String notes,
                boolean existingEntry
        ) {
            this.entryId = entryId;
            this.dayOfWeek = dayOfWeek;
            this.workDate = workDate;
            this.dayType = dayType;
            this.durationText = durationText;
            this.tags = tags;
            this.notes = notes;
            this.existingEntry = existingEntry;
        }

        static EditableWeeklyRow from(WeeklyTimesheetRow row) {
            return new EditableWeeklyRow(
                    row.entryId(),
                    row.dayOfWeek(),
                    row.workDate(),
                    row.dayType(),
                    row.duration().toDisplayText(),
                    row.tags(),
                    row.notes(),
                    row.existingEntry()
            );
        }

        Optional<UUID> entryId() {
            return entryId;
        }

        DayOfWeek dayOfWeek() {
            return dayOfWeek;
        }

        LocalDate workDate() {
            return workDate;
        }

        DayType dayType() {
            return dayType;
        }

        void setDayType(DayType dayType) {
            this.dayType = dayType;
        }

        String durationText() {
            return durationText;
        }

        void setDurationText(String durationText) {
            this.durationText = durationText == null ? "" : durationText.trim();
        }

        String tags() {
            return tags;
        }

        void setTags(String tags) {
            this.tags = tags == null ? "" : tags.trim();
        }

        String notes() {
            return notes;
        }

        void setNotes(String notes) {
            this.notes = notes == null ? "" : notes.trim();
        }

        boolean existingEntry() {
            return existingEntry;
        }
    }
}
