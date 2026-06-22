package com.workhour.ui.reports;

import com.workhour.application.usecase.LoadPayrollReportUseCase;
import com.workhour.application.usecase.LoadUserSettingsUseCase;
import com.workhour.domain.payroll.PayrollReport;
import com.workhour.domain.payroll.PayrollReportSummary;
import com.workhour.domain.settings.UserSettings;
import com.workhour.ui.charts.ComparisonBarChartPanel;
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
import javax.swing.JSpinner;
import javax.swing.JTable;
import javax.swing.SpinnerNumberModel;
import javax.swing.SwingWorker;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Currency;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.ExecutionException;

public final class IncomeReportPanel extends JPanel {
    private final LoadPayrollReportUseCase payrollUseCase;
    private final LoadUserSettingsUseCase settingsUseCase;
    private final JSpinner yearSpinner = new JSpinner(new SpinnerNumberModel(LocalDate.now().getYear(), 2000, 2100, 1));
    private final JPanel summaryCards = new JPanel(new GridLayout(1, 4, 12, 12));
    private final ComparisonBarChartPanel chart = new ComparisonBarChartPanel();
    private final DefaultTableModel model = new DefaultTableModel(new Object[]{"Month", "Total Hours Worked", "Total Hours Expected", "Hours Over/Less", "Calculated Pay", "Expected Pay", "Money Lost/Extra Earned", "Issues"}, 0) {
        @Override public boolean isCellEditable(int row, int column) { return false; }
    };
    private final JTable table = new JTable(model);
    private List<PayrollReport> currentReports = List.of();

    public IncomeReportPanel(LoadPayrollReportUseCase payrollUseCase, LoadUserSettingsUseCase settingsUseCase) {
        super(new BorderLayout(12, 12));
        this.payrollUseCase = Objects.requireNonNull(payrollUseCase);
        this.settingsUseCase = Objects.requireNonNull(settingsUseCase);
        buildLayout();
        calculate();
    }

    private void buildLayout() {
        setBorder(BorderFactory.createEmptyBorder(18, 18, 18, 18));
        JLabel title = new JLabel("Income / Lost-Earned Report");
        title.setFont(title.getFont().deriveFont(Font.BOLD, 22f));
        JLabel description = new JLabel("Shows calculated income vs expected income, including money lost or extra earned from hours above/below target.");
        JButton calculateButton = new JButton("Calculate");
        JButton exportButton = new JButton("Export CSV");
        JButton printableButton = new JButton("Printable Report");
        calculateButton.addActionListener(event -> calculate());
        exportButton.addActionListener(event -> CsvExportSupport.exportTable(this, table, "workhour-income-report-" + yearSpinner.getValue() + ".csv"));
        printableButton.addActionListener(event -> savePrintable());
        JPanel filters = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        filters.add(new JLabel("Year")); filters.add(yearSpinner); filters.add(calculateButton); filters.add(exportButton); filters.add(printableButton);
        JPanel header = new JPanel(new BorderLayout(8, 8));
        JPanel text = new JPanel(new GridLayout(0, 1, 0, 4)); text.add(title); text.add(description);
        header.add(text, BorderLayout.CENTER); header.add(filters, BorderLayout.EAST);
        table.setAutoCreateRowSorter(true); TableSupport.configureStandardTable(table);
        JPanel middle = new JPanel(new GridLayout(1, 2, 12, 12));
        middle.add(new JScrollPane(table)); middle.add(chart);
        JPanel body = new JPanel(new BorderLayout(12, 12));
        body.add(summaryCards, BorderLayout.NORTH); body.add(middle, BorderLayout.CENTER);
        add(header, BorderLayout.NORTH); add(body, BorderLayout.CENTER);
    }

    private void calculate() {
        int year = (Integer) yearSpinner.getValue();
        SwingWorker<List<PayrollReport>, Void> worker = new SwingWorker<>() {
            @Override protected List<PayrollReport> doInBackground() {
                UserSettings settings = settingsUseCase.execute();
                Currency display = settings.displayCurrency();
                List<PayrollReport> results = new ArrayList<>();
                for (int month = 1; month <= 12; month++) {
                    YearMonth ym = YearMonth.of(year, month);
                    results.add(payrollUseCase.execute(ym.atDay(1), ym.atEndOfMonth(), display));
                }
                return List.copyOf(results);
            }
            @Override protected void done() {
                try { currentReports = get(); render(); }
                catch (InterruptedException exception) { Thread.currentThread().interrupt(); }
                catch (ExecutionException exception) { JOptionPane.showMessageDialog(IncomeReportPanel.this, exception.getCause().getMessage(), "Income report error", JOptionPane.ERROR_MESSAGE); }
            }
        };
        worker.execute();
    }

    private void render() {
        model.setRowCount(0);
        BigDecimal calculated = BigDecimal.ZERO;
        BigDecimal expected = BigDecimal.ZERO;
        int workedMinutes = 0;
        int expectedMinutes = 0;
        int issues = 0;
        Currency currency = null;
        List<ComparisonBarChartPanel.BarPoint> points = new ArrayList<>();
        for (PayrollReport report : currentReports) {
            PayrollReportSummary s = report.summary();
            currency = s.displayCurrency();
            calculated = calculated.add(s.convertedGrossTotal());
            expected = expected.add(s.expectedConvertedGrossTotal());
            workedMinutes += s.totalHoursWorked().totalMinutes();
            expectedMinutes += s.totalHoursExpected().totalMinutes();
            issues += s.issueCount();
            String month = YearMonth.from(report.startDate()).getMonth().toString();
            model.addRow(new Object[]{month, s.totalHoursWorked().toDisplayText(), s.totalHoursExpected().toDisplayText(), s.hoursVarianceLabel(), money(currency, s.convertedGrossTotal()), money(currency, s.expectedConvertedGrossTotal()), s.payVarianceLabel(), s.issueCount()});
            points.add(new ComparisonBarChartPanel.BarPoint(month.substring(0, 3), s.totalHoursWorked().totalMinutes(), s.totalHoursExpected().totalMinutes()));
        }
        renderSummary(currency == null ? Currency.getInstance("GBP") : currency, calculated, expected, workedMinutes, expectedMinutes, issues);
        chart.setData("Yearly Hours: Worked vs Expected", points);
        TableSupport.adjustColumnWidthsLater(table);
    }

    private void renderSummary(Currency currency, BigDecimal calculated, BigDecimal expected, int workedMinutes, int expectedMinutes, int issues) {
        summaryCards.removeAll();
        BigDecimal diff = calculated.subtract(expected);
        summaryCards.add(new SummaryCard("Total Hours Worked", duration(workedMinutes), "Expected " + duration(expectedMinutes)));
        summaryCards.add(new SummaryCard("Calculated Income", money(currency, calculated), "Actual paid value"));
        summaryCards.add(new SummaryCard("Expected Income", money(currency, expected), "Target paid value"));
        summaryCards.add(new SummaryCard("Money Lost / Extra", (diff.signum() >= 0 ? "Extra " : "Lost ") + money(currency, diff.abs()), "Issues: " + issues));
        summaryCards.revalidate(); summaryCards.repaint();
    }

    private void savePrintable() {
        if (currentReports.isEmpty()) { JOptionPane.showMessageDialog(this, "Calculate the report first."); return; }
        StringBuilder body = new StringBuilder();
        body.append("Income / Lost-Earned Report for ").append(yearSpinner.getValue()).append("\n\n");
        for (int row = 0; row < model.getRowCount(); row++) {
            body.append(model.getValueAt(row, 0)).append(" | Worked ").append(model.getValueAt(row, 1))
                    .append(" | Expected ").append(model.getValueAt(row, 2))
                    .append(" | Pay ").append(model.getValueAt(row, 4))
                    .append(" | Expected Pay ").append(model.getValueAt(row, 5))
                    .append(" | ").append(model.getValueAt(row, 6)).append('\n');
        }
        ReportExportSupport.saveTextReport(this, "Income / Lost-Earned Report", body.toString(), "workhour-income-report-" + yearSpinner.getValue() + ".txt");
    }

    private String duration(int minutes) { return (minutes / 60) + ":" + String.format("%02d", Math.abs(minutes % 60)); }
    private String money(Currency currency, BigDecimal amount) { return currency.getCurrencyCode() + " " + amount.toPlainString(); }
}
