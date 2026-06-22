package com.workhour.ui.diagnostics;

import com.workhour.application.usecase.RunSystemHealthCheckUseCase;
import com.workhour.domain.diagnostics.HealthCheckResult;
import com.workhour.domain.diagnostics.SystemHealthReport;
import com.workhour.ui.export.CsvExportSupport;

import com.workhour.ui.table.TableSupport;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.SwingWorker;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.Font;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.ExecutionException;

public final class SystemHealthPanel extends JPanel {

    private static final DateTimeFormatter DATE_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final RunSystemHealthCheckUseCase runSystemHealthCheckUseCase;
    private final JLabel summaryLabel = new JLabel("Click Run Checks to verify the application setup.");
    private final JButton runButton = new JButton("Run Checks");
    private final JButton exportButton = new JButton("Export CSV");
    private final DefaultTableModel tableModel = new DefaultTableModel(new Object[]{"Status", "Check", "Details", "Recommended Action"}, 0) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };
    private final JTable table = new JTable(tableModel);

    public SystemHealthPanel(RunSystemHealthCheckUseCase runSystemHealthCheckUseCase) {
        super(new BorderLayout(12, 12));
        this.runSystemHealthCheckUseCase = runSystemHealthCheckUseCase;
        buildLayout();
        runChecks();
    }

    private void buildLayout() {
        setBorder(BorderFactory.createEmptyBorder(18, 18, 18, 18));

        JLabel title = new JLabel("System Health");
        title.setFont(title.getFont().deriveFont(Font.BOLD, 22f));

        JPanel headerText = new JPanel(new BorderLayout(4, 4));
        headerText.add(title, BorderLayout.NORTH);
        headerText.add(summaryLabel, BorderLayout.CENTER);

        exportButton.setEnabled(false);
        runButton.addActionListener(event -> runChecks());
        exportButton.addActionListener(event -> CsvExportSupport.exportTable(this, table, "workhour-system-health.csv"));

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        actions.add(runButton);
        actions.add(exportButton);

        JPanel header = new JPanel(new BorderLayout(12, 8));
        header.add(headerText, BorderLayout.CENTER);
        header.add(actions, BorderLayout.EAST);

        table.setAutoCreateRowSorter(true);
        TableSupport.configureStandardTable(table);
        table.getColumnModel().getColumn(0).setPreferredWidth(90);
        table.getColumnModel().getColumn(1).setPreferredWidth(190);
        table.getColumnModel().getColumn(2).setPreferredWidth(420);
        table.getColumnModel().getColumn(3).setPreferredWidth(420);

        add(header, BorderLayout.NORTH);
        add(new JScrollPane(table), BorderLayout.CENTER);
    }

    private void runChecks() {
        runButton.setEnabled(false);
        exportButton.setEnabled(false);
        summaryLabel.setText("Running checks...");
        tableModel.setRowCount(0);

        SwingWorker<SystemHealthReport, Void> worker = new SwingWorker<>() {
            @Override
            protected SystemHealthReport doInBackground() {
                return runSystemHealthCheckUseCase.execute();
            }

            @Override
            protected void done() {
                try {
                    SystemHealthReport report = get();
                    renderReport(report);
                } catch (InterruptedException exception) {
                    Thread.currentThread().interrupt();
                    summaryLabel.setText("System health check was interrupted.");
                } catch (ExecutionException exception) {
                    summaryLabel.setText("System health check failed.");
                    JOptionPane.showMessageDialog(SystemHealthPanel.this,
                            "System health check failed: " + exception.getCause().getMessage(),
                            "System Health",
                            JOptionPane.ERROR_MESSAGE);
                } finally {
                    runButton.setEnabled(true);
                }
            }
        };
        worker.execute();
    }

    private void renderReport(SystemHealthReport report) {
        tableModel.setRowCount(0);
        for (HealthCheckResult check : report.checks()) {
            tableModel.addRow(new Object[]{
                    check.status(),
                    check.checkName(),
                    check.details(),
                    check.action()
            });
        }
        summaryLabel.setText("Generated " + DATE_TIME_FORMATTER.format(report.generatedAt())
                + " | Pass: " + report.passCount()
                + " | Warning: " + report.warningCount()
                + " | Fail: " + report.failCount()
                + " | " + (report.healthy() ? "No blocking failures." : "Blocking failures need attention."));
        exportButton.setEnabled(tableModel.getRowCount() > 0);
    }
}
