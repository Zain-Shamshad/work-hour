package com.workhour.ui.reports;

import com.workhour.application.reporting.BusinessReport;
import com.workhour.application.reporting.BusinessReportRow;
import com.workhour.application.usecase.LoadBusinessReportUseCase;
import com.workhour.domain.value.WorkDuration;
import com.workhour.ui.components.SummaryCard;
import com.workhour.ui.export.CsvExportSupport;
import com.workhour.ui.table.TableSupport;

import javax.swing.BorderFactory;
import javax.swing.JButton;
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
import java.awt.GridLayout;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Currency;
import java.util.Objects;
import java.util.concurrent.ExecutionException;

public final class BusinessReportsPanel extends JPanel {
    private final LoadBusinessReportUseCase loadBusinessReportUseCase;
    private final JTextField startDateField = new JTextField(10);
    private final JTextField endDateField = new JTextField(10);
    private final JTextField currencyField = new JTextField("GBP", 4);
    private final JPanel summaryPanel = new JPanel(new GridLayout(1, 5, 12, 12));
    private final DefaultTableModel tableModel = new DefaultTableModel(new Object[]{
            "Profile", "Entries", "Total Hours Worked", "Total Hours Expected", "Hours Over/Less",
            "Calculated Pay", "Expected Pay", "Pay Over/Less", "Profile ID"
    }, 0) { @Override public boolean isCellEditable(int row, int column) { return false; } };
    private final JTable table = new JTable(tableModel);
    private final JLabel statusLabel = new JLabel(" ");

    public BusinessReportsPanel(LoadBusinessReportUseCase loadBusinessReportUseCase) {
        super(new BorderLayout(12, 12));
        this.loadBusinessReportUseCase = Objects.requireNonNull(loadBusinessReportUseCase, "loadBusinessReportUseCase cannot be null");
        buildLayout();
        loadThisMonth();
    }

    private void buildLayout() {
        setBorder(BorderFactory.createEmptyBorder(18, 18, 18, 18));
        JLabel title = new JLabel("Business Reports");
        title.setFont(title.getFont().deriveFont(Font.BOLD, 22f));
        JLabel description = new JLabel("Combined business view across all active profiles. Includes hours-based and money-based reporting.");
        JButton calculateButton = new JButton("Calculate");
        JButton thisMonthButton = new JButton("This Month");
        JButton thisYearButton = new JButton("This Year");
        JButton exportButton = new JButton("Export CSV");
        calculateButton.addActionListener(event -> calculate());
        thisMonthButton.addActionListener(event -> loadThisMonth());
        thisYearButton.addActionListener(event -> loadThisYear());
        exportButton.addActionListener(event -> CsvExportSupport.exportTable(this, table, "workhour-business-report.csv"));
        JPanel filters = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        filters.add(new JLabel("Start")); filters.add(startDateField);
        filters.add(new JLabel("End")); filters.add(endDateField);
        filters.add(new JLabel("Currency")); filters.add(currencyField);
        filters.add(calculateButton); filters.add(thisMonthButton); filters.add(thisYearButton); filters.add(exportButton);
        JPanel header = new JPanel(new BorderLayout(8, 8));
        JPanel text = new JPanel(new GridLayout(0, 1, 0, 4));
        text.add(title); text.add(description);
        header.add(text, BorderLayout.NORTH); header.add(filters, BorderLayout.SOUTH);
        table.setAutoCreateRowSorter(true);
        TableSupport.configureStandardTable(table);
        JPanel center = new JPanel(new BorderLayout(12, 12));
        center.add(summaryPanel, BorderLayout.NORTH);
        center.add(new JScrollPane(table), BorderLayout.CENTER);
        add(header, BorderLayout.NORTH);
        add(center, BorderLayout.CENTER);
        add(statusLabel, BorderLayout.SOUTH);
    }

    private void loadThisMonth() {
        YearMonth month = YearMonth.now();
        startDateField.setText(month.atDay(1).toString());
        endDateField.setText(month.atEndOfMonth().toString());
        calculate();
    }

    private void loadThisYear() {
        int year = LocalDate.now().getYear();
        startDateField.setText(LocalDate.of(year, 1, 1).toString());
        endDateField.setText(LocalDate.of(year, 12, 31).toString());
        calculate();
    }

    private void calculate() {
        try {
            LocalDate start = LocalDate.parse(startDateField.getText().strip());
            LocalDate end = LocalDate.parse(endDateField.getText().strip());
            Currency currency = Currency.getInstance(currencyField.getText().strip().toUpperCase());
            statusLabel.setText("Loading business report...");
            SwingWorker<BusinessReport, Void> worker = new SwingWorker<>() {
                @Override protected BusinessReport doInBackground() { return loadBusinessReportUseCase.execute(start, end, currency); }
                @Override protected void done() {
                    try { render(get()); }
                    catch (InterruptedException exception) { Thread.currentThread().interrupt(); statusLabel.setText("Report loading was interrupted."); }
                    catch (ExecutionException exception) { statusLabel.setText("Report loading failed: " + exception.getCause().getMessage()); }
                }
            };
            worker.execute();
        } catch (Exception exception) {
            JOptionPane.showMessageDialog(this, exception.getMessage(), "Business report error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void render(BusinessReport report) {
        summaryPanel.removeAll();
        summaryPanel.add(new SummaryCard("Total Hours Worked", report.totalHoursWorked().toDisplayText(), "All profiles combined"));
        summaryPanel.add(new SummaryCard("Total Hours Expected", report.totalHoursExpected().toDisplayText(), report.hoursVariance()));
        summaryPanel.add(new SummaryCard("Calculated Pay", money(report.displayCurrency(), report.calculatedPay()), "All profiles"));
        summaryPanel.add(new SummaryCard("Expected Pay", money(report.displayCurrency(), report.expectedPay()), report.payVariance()));
        summaryPanel.add(new SummaryCard("Profiles", String.valueOf(report.rows().size()), "Active profiles included"));
        tableModel.setRowCount(0);
        for (BusinessReportRow row : report.rows()) {
            tableModel.addRow(new Object[]{row.profileName(), row.entryCount(), row.totalHoursWorked(), row.totalHoursExpected(), row.hoursVariance(),
                    money(row.displayCurrency(), row.calculatedPay()), money(row.displayCurrency(), row.expectedPay()), row.payVariance(), row.profileId()});
        }
        TableSupport.adjustColumnWidthsLater(table);
        summaryPanel.revalidate();
        summaryPanel.repaint();
        statusLabel.setText("Loaded combined business report from " + report.startDate() + " to " + report.endDate() + ".");
    }

    private String money(Currency currency, BigDecimal amount) {
        return currency.getCurrencyCode() + " " + amount.toPlainString();
    }
}
