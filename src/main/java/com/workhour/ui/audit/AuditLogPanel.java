package com.workhour.ui.audit;

import com.workhour.application.usecase.LoadAuditLogsUseCase;
import com.workhour.domain.audit.AuditLogEntry;
import com.workhour.domain.audit.AuditLogFilter;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.SwingWorker;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.Font;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.ExecutionException;

public final class AuditLogPanel extends JPanel {
    private final LoadAuditLogsUseCase loadAuditLogsUseCase;
    private final JTextField searchField = new JTextField("", 18);
    private final JTextField fromDateField = new JTextField("", 10);
    private final JTextField toDateField = new JTextField("", 10);
    private final JTextField limitField = new JTextField("500", 5);
    private final JComboBox<String> eventTypeCombo = new JComboBox<>();
    private final DefaultTableModel tableModel = new DefaultTableModel(new Object[]{"Created At", "Event Type", "Summary", "Entity Type", "Entity ID"}, 0) {
        @Override public boolean isCellEditable(int row, int column) { return false; }
    };
    private final JTable table = new JTable(tableModel);
    private List<AuditLogEntry> loadedEntries = List.of();

    public AuditLogPanel(LoadAuditLogsUseCase loadAuditLogsUseCase) {
        this.loadAuditLogsUseCase = Objects.requireNonNull(loadAuditLogsUseCase, "loadAuditLogsUseCase cannot be null");
        buildLayout();
        reloadEventTypes();
        reloadLogs();
    }

    private void buildLayout() {
        setLayout(new BorderLayout(12, 12));
        setBorder(BorderFactory.createEmptyBorder(18, 18, 18, 18));

        JLabel title = new JLabel("Audit Log");
        title.setFont(title.getFont().deriveFont(Font.BOLD, 22f));
        JLabel help = new JLabel("Trace imports, approvals, corrections, weekly edits, rates, currency, tags, holidays, backup, and restore events.");

        table.setRowHeight(28);
        table.setAutoCreateRowSorter(true);
        table.getColumnModel().getColumn(0).setPreferredWidth(150);
        table.getColumnModel().getColumn(1).setPreferredWidth(190);
        table.getColumnModel().getColumn(2).setPreferredWidth(560);
        table.getColumnModel().getColumn(3).setPreferredWidth(120);
        table.getColumnModel().getColumn(4).setPreferredWidth(250);

        JButton loadButton = new JButton("Load");
        JButton clearButton = new JButton("Clear Filters");
        JButton exportButton = new JButton("Export CSV");
        loadButton.addActionListener(event -> reloadLogs());
        clearButton.addActionListener(event -> clearFilters());
        exportButton.addActionListener(event -> exportCsv());

        JPanel filters = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        filters.add(new JLabel("Search"));
        filters.add(searchField);
        filters.add(new JLabel("Event"));
        filters.add(eventTypeCombo);
        filters.add(new JLabel("From"));
        filters.add(fromDateField);
        filters.add(new JLabel("To"));
        filters.add(toDateField);
        filters.add(new JLabel("Limit"));
        filters.add(limitField);
        filters.add(loadButton);
        filters.add(clearButton);
        filters.add(exportButton);

        JPanel header = new JPanel(new BorderLayout(8, 8));
        header.add(title, BorderLayout.NORTH);
        header.add(help, BorderLayout.CENTER);
        header.add(filters, BorderLayout.SOUTH);

        add(header, BorderLayout.NORTH);
        add(new JScrollPane(table), BorderLayout.CENTER);
    }

    private void reloadEventTypes() {
        eventTypeCombo.removeAllItems();
        eventTypeCombo.addItem("All");
        try {
            for (String type : loadAuditLogsUseCase.eventTypes()) {
                eventTypeCombo.addItem(type);
            }
        } catch (Exception ignored) {
            // The audit table may be empty on first application launch. The main load will show the actual error if needed.
        }
    }

    private void clearFilters() {
        searchField.setText("");
        fromDateField.setText("");
        toDateField.setText("");
        limitField.setText("500");
        eventTypeCombo.setSelectedIndex(0);
        reloadLogs();
    }

    private void reloadLogs() {
        AuditLogFilter filter;
        try {
            filter = buildFilter();
        } catch (Exception exception) {
            JOptionPane.showMessageDialog(this, exception.getMessage(), "Audit filter error", JOptionPane.ERROR_MESSAGE);
            return;
        }

        tableModel.setRowCount(0);
        tableModel.addRow(new Object[]{"Loading...", "", "", "", ""});

        SwingWorker<List<AuditLogEntry>, Void> worker = new SwingWorker<>() {
            @Override
            protected List<AuditLogEntry> doInBackground() {
                return loadAuditLogsUseCase.execute(filter);
            }

            @Override
            protected void done() {
                try {
                    loadedEntries = get();
                    renderLogs(loadedEntries);
                    reloadEventTypes();
                } catch (InterruptedException exception) {
                    Thread.currentThread().interrupt();
                    renderError("Audit log loading was interrupted.");
                } catch (ExecutionException exception) {
                    renderError("Unable to load audit logs: " + exception.getCause().getMessage());
                }
            }
        };
        worker.execute();
    }

    private AuditLogFilter buildFilter() {
        String eventType = eventTypeCombo.getSelectedItem() == null ? "" : eventTypeCombo.getSelectedItem().toString();
        if ("All".equals(eventType)) {
            eventType = "";
        }
        LocalDate from = parseOptionalDate(fromDateField.getText());
        LocalDate to = parseOptionalDate(toDateField.getText());
        int limit = limitField.getText().trim().isBlank() ? 500 : Integer.parseInt(limitField.getText().trim());
        return new AuditLogFilter(searchField.getText(), eventType, from, to, limit);
    }

    private LocalDate parseOptionalDate(String value) {
        if (value == null || value.trim().isBlank()) {
            return null;
        }
        return LocalDate.parse(value.trim());
    }

    private void renderLogs(List<AuditLogEntry> entries) {
        tableModel.setRowCount(0);
        for (AuditLogEntry entry : entries) {
            tableModel.addRow(new Object[]{
                    entry.createdAt(),
                    entry.eventType(),
                    entry.eventSummary(),
                    entry.entityType(),
                    entry.entityId() == null ? "" : entry.entityId().toString()
            });
        }
        if (entries.isEmpty()) {
            tableModel.addRow(new Object[]{"", "", "No audit events found for the selected filters.", "", ""});
        }
    }

    private void renderError(String message) {
        loadedEntries = List.of();
        tableModel.setRowCount(0);
        tableModel.addRow(new Object[]{"", "ERROR", message, "", ""});
    }

    private void exportCsv() {
        if (loadedEntries.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Load audit logs before exporting.");
            return;
        }
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("Export Audit Log CSV");
        chooser.setSelectedFile(new java.io.File("workhour-audit-log.csv"));
        int result = chooser.showSaveDialog(this);
        if (result != JFileChooser.APPROVE_OPTION) {
            return;
        }
        Path target = chooser.getSelectedFile().toPath();
        if (!target.getFileName().toString().toLowerCase().endsWith(".csv")) {
            target = target.resolveSibling(target.getFileName() + ".csv");
        }
        try {
            Files.writeString(target, toCsv(loadedEntries));
            JOptionPane.showMessageDialog(this, "Audit log exported to:\n" + target);
        } catch (IOException exception) {
            JOptionPane.showMessageDialog(this, exception.getMessage(), "CSV export error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private String toCsv(List<AuditLogEntry> entries) {
        List<String> lines = new ArrayList<>();
        lines.add("Created At,Event Type,Summary,Entity Type,Entity ID");
        for (AuditLogEntry entry : entries) {
            lines.add(String.join(",",
                    csv(entry.createdAt().toString()),
                    csv(entry.eventType()),
                    csv(entry.eventSummary()),
                    csv(entry.entityType()),
                    csv(entry.entityId() == null ? "" : entry.entityId().toString())
            ));
        }
        return String.join(System.lineSeparator(), lines);
    }

    private String csv(String value) {
        String safe = value == null ? "" : value;
        return "\"" + safe.replace("\"", "\"\"") + "\"";
    }
}
