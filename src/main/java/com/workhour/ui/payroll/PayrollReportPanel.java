package com.workhour.ui.payroll;

import com.workhour.application.usecase.LoadPayrollReportUseCase;
import com.workhour.application.usecase.LoadUserSettingsUseCase;
import com.workhour.domain.payroll.PayrollDayCalculation;
import com.workhour.domain.payroll.PayrollReport;
import com.workhour.domain.payroll.PayrollReportSummary;
import com.workhour.ui.components.SummaryCard;
import com.workhour.ui.export.CsvExportSupport;
import com.workhour.ui.export.ReportExportSupport;

import com.workhour.ui.table.TableSupport;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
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
import java.util.stream.Collectors;

public final class PayrollReportPanel extends JPanel {
    private final LoadPayrollReportUseCase loadPayrollReportUseCase;
    private final LoadUserSettingsUseCase loadUserSettingsUseCase;
    private final JTextField startDateField = new JTextField(10);
    private final JTextField endDateField = new JTextField(10);
    private final JTextField displayCurrencyField = new JTextField("GBP", 4);
    private final JPanel summaryPanel = new JPanel(new GridLayout(1, 4, 12, 12));
    private final DefaultTableModel tableModel = new DefaultTableModel(new Object[]{"Date", "Day Type", "Duration", "Category", "Multiplier", "Rate", "Source", "Converted", "Tags", "Explanation"}, 0) {
        @Override public boolean isCellEditable(int row, int column) { return false; }
    };
    private final JTable table = new JTable(tableModel);
    private final JTextArea issuesArea = new JTextArea(5, 80);
    private PayrollReport currentReport;

    public PayrollReportPanel(LoadPayrollReportUseCase loadPayrollReportUseCase) {
        this(loadPayrollReportUseCase, null);
    }

    public PayrollReportPanel(LoadPayrollReportUseCase loadPayrollReportUseCase, LoadUserSettingsUseCase loadUserSettingsUseCase) {
        this.loadPayrollReportUseCase = Objects.requireNonNull(loadPayrollReportUseCase, "loadPayrollReportUseCase cannot be null");
        this.loadUserSettingsUseCase = loadUserSettingsUseCase;
        buildLayout();
        loadPreferredDisplayCurrency();
        loadThisMonth();
    }

    private void buildLayout() {
        setLayout(new BorderLayout(12, 12));
        setBorder(BorderFactory.createEmptyBorder(18, 18, 18, 18));
        JLabel title = new JLabel("Payroll Breakdown");
        title.setFont(title.getFont().deriveFont(Font.BOLD, 22f));
        JButton calculateButton = new JButton("Calculate");
        JButton thisMonthButton = new JButton("This Month");
        JButton thisYearButton = new JButton("This Year");
        JButton exportCsvButton = new JButton("Export CSV");
        JButton printableButton = new JButton("Printable Report");
        calculateButton.addActionListener(event -> calculateReport());
        thisMonthButton.addActionListener(event -> loadThisMonth());
        thisYearButton.addActionListener(event -> loadThisYear());
        exportCsvButton.addActionListener(event -> exportCsv());
        printableButton.addActionListener(event -> savePrintableReport());
        JPanel filters = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        filters.add(new JLabel("Start")); filters.add(startDateField);
        filters.add(new JLabel("End")); filters.add(endDateField);
        filters.add(new JLabel("Display currency")); filters.add(displayCurrencyField);
        filters.add(calculateButton); filters.add(thisMonthButton); filters.add(thisYearButton);
        filters.add(exportCsvButton); filters.add(printableButton);
        JPanel header = new JPanel(new BorderLayout(8, 8));
        header.add(title, BorderLayout.NORTH); header.add(filters, BorderLayout.CENTER);
        table.setAutoCreateRowSorter(true); TableSupport.configureStandardTable(table); table.getColumnModel().getColumn(9).setPreferredWidth(360);
        issuesArea.setEditable(false); issuesArea.setLineWrap(true); issuesArea.setWrapStyleWord(true);
        JPanel center = new JPanel(new BorderLayout(12, 12));
        center.add(summaryPanel, BorderLayout.NORTH); center.add(new JScrollPane(table), BorderLayout.CENTER); center.add(new JScrollPane(issuesArea), BorderLayout.SOUTH);
        add(header, BorderLayout.NORTH); add(center, BorderLayout.CENTER);
    }


    private void loadPreferredDisplayCurrency() {
        if (loadUserSettingsUseCase == null) {
            return;
        }
        try {
            displayCurrencyField.setText(loadUserSettingsUseCase.execute().displayCurrency().getCurrencyCode());
        } catch (Exception ignored) {
            // Keep the built-in default if settings cannot be loaded.
        }
    }

    private void loadThisMonth() {
        YearMonth currentMonth = YearMonth.now();
        startDateField.setText(currentMonth.atDay(1).toString());
        endDateField.setText(currentMonth.atEndOfMonth().toString());
        calculateReport();
    }

    private void loadThisYear() {
        int currentYear = LocalDate.now().getYear();
        startDateField.setText(LocalDate.of(currentYear, 1, 1).toString());
        endDateField.setText(LocalDate.of(currentYear, 12, 31).toString());
        calculateReport();
    }

    private void calculateReport() {
        try {
            LocalDate startDate = LocalDate.parse(startDateField.getText().trim());
            LocalDate endDate = LocalDate.parse(endDateField.getText().trim());
            Currency displayCurrency = Currency.getInstance(displayCurrencyField.getText().trim().toUpperCase());
            renderReport(loadPayrollReportUseCase.execute(startDate, endDate, displayCurrency));
        } catch (Exception exception) {
            JOptionPane.showMessageDialog(this, exception.getMessage(), "Payroll calculation error", JOptionPane.ERROR_MESSAGE);
        }
    }


    private void exportCsv() {
        CsvExportSupport.exportTable(this, table, "workhour-payroll-" + startDateField.getText().trim() + "-to-" + endDateField.getText().trim() + ".csv");
    }

    private void savePrintableReport() {
        if (currentReport == null) {
            JOptionPane.showMessageDialog(this, "Calculate payroll before saving a printable report.");
            return;
        }
        PayrollReportSummary summary = currentReport.summary();
        StringBuilder builder = new StringBuilder();
        builder.append("Range: ").append(currentReport.startDate()).append(" to ").append(currentReport.endDate()).append('\n');
        builder.append("Total Hours Worked: ").append(summary.totalHoursWorked().toDisplayText()).append('\n');
        builder.append("Total Hours Expected: ").append(summary.totalHoursExpected().toDisplayText()).append('\n');
        builder.append("Hours Over/Less: ").append(summary.hoursVarianceLabel()).append('\n');
        builder.append("Regular hours: ").append(summary.regularHours().toDisplayText()).append('\n');
        builder.append("Weekend hours: ").append(summary.weekendHours().toDisplayText()).append('\n');
        builder.append("Double-pay hours: ").append(summary.doublePayHours().toDisplayText()).append('\n');
        builder.append("Holiday hours: ").append(summary.holidayHours().toDisplayText()).append('\n');
        builder.append("Paid leave hours: ").append(summary.paidLeaveHours().toDisplayText()).append('\n');
        builder.append("Unpaid hours: ").append(summary.unpaidHours().toDisplayText()).append('\n');
        builder.append("Source gross: ").append(moneyText(summary.sourceCurrency(), summary.sourceGrossTotal())).append('\n');
        builder.append("Calculated Pay: ").append(moneyText(summary.displayCurrency(), summary.convertedGrossTotal())).append('\n');
        builder.append("Expected Pay: ").append(moneyText(summary.displayCurrency(), summary.expectedConvertedGrossTotal())).append('\n');
        builder.append("Pay Over/Less: ").append(summary.payVarianceLabel()).append('\n');
        builder.append("Rounding difference: ").append(summary.roundingDifference().toPlainString()).append("\n\n");
        builder.append(String.format("%-12s %-22s %-10s %-14s %-10s %-18s %-18s %s%n", "Date", "Day Type", "Hours", "Category", "Mult", "Source", "Converted", "Explanation"));
        builder.append("----------------------------------------------------------------------------------------------------------------\n");
        for (PayrollDayCalculation c : currentReport.dayCalculations()) {
            builder.append(String.format("%-12s %-22s %-10s %-14s %-10s %-18s %-18s %s%n",
                    c.workDate(), c.dayType().name(), c.duration().toDisplayText(), c.payCategory().name(), c.multiplier(),
                    c.sourceAmountText(), c.convertedAmountText(), String.join(" | ", c.explanations())));
        }
        if (!currentReport.issues().isEmpty()) {
            builder.append("\nIssues:\n");
            for (String issue : currentReport.issues()) {
                builder.append("- ").append(issue).append('\n');
            }
        }
        ReportExportSupport.saveTextReport(this,
                "Payroll Breakdown " + currentReport.startDate() + " to " + currentReport.endDate(),
                builder.toString(),
                "workhour-payroll-" + currentReport.startDate() + "-to-" + currentReport.endDate() + ".txt");
    }

    private void renderReport(PayrollReport report) {
        currentReport = report;
        tableModel.setRowCount(0);
        for (PayrollDayCalculation c : report.dayCalculations()) {
            tableModel.addRow(new Object[]{c.workDate(), c.dayType(), c.duration(), c.payCategory(), c.multiplier(), c.sourceCurrency().getCurrencyCode() + " " + formatRate(c.hourlyRate()), c.sourceAmountText(), c.convertedAmountText(), String.join(", ", c.tags()), String.join(" | ", c.explanations())});
        }
        renderSummary(report.summary());
        issuesArea.setText(report.issues().isEmpty() ? "No payroll issues for this range. Every calculated day explains the rate, multiplier, and conversion used." : report.issues().stream().map(issue -> "- " + issue).collect(Collectors.joining("\n")));
        TableSupport.adjustColumnWidthsLater(table);
    }

    private void renderSummary(PayrollReportSummary summary) {
        summaryPanel.removeAll();
        summaryPanel.add(new SummaryCard("Total Hours Worked", summary.totalHoursWorked().toString(), "Expected " + summary.totalHoursExpected() + " | " + summary.hoursVarianceLabel()));
        summaryPanel.add(new SummaryCard("Calculated Pay", moneyText(summary.displayCurrency(), summary.convertedGrossTotal()), "Expected " + moneyText(summary.displayCurrency(), summary.expectedConvertedGrossTotal())));
        summaryPanel.add(new SummaryCard("Pay Over/Less", summary.payVarianceLabel(), "Calculated minus expected pay"));
        summaryPanel.add(new SummaryCard("Issues", String.valueOf(summary.issueCount()), "Missing rate/conversion warnings"));
        summaryPanel.revalidate(); summaryPanel.repaint();
    }


    private String formatRate(BigDecimal value) {
        int scale = 4;
        try {
            if (loadUserSettingsUseCase != null) {
                scale = loadUserSettingsUseCase.execute().rateScale();
            }
        } catch (Exception ignored) {
            // Keep sane default.
        }
        return value.setScale(scale, java.math.RoundingMode.HALF_UP).toPlainString();
    }

    private String moneyText(Currency currency, BigDecimal amount) { return currency.getCurrencyCode() + " " + amount.toPlainString(); }
}
