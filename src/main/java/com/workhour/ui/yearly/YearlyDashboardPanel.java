package com.workhour.ui.yearly;

import com.workhour.application.usecase.LoadYearlyDashboardUseCase;
import com.workhour.application.yearly.YearlyDashboard;
import com.workhour.application.yearly.YearlyMonthSummary;
import com.workhour.ui.components.SummaryCard;
import com.workhour.ui.export.CsvExportSupport;
import com.workhour.ui.export.ReportExportSupport;

import com.workhour.ui.table.TableSupport;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.ListSelectionModel;
import javax.swing.SwingWorker;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.time.Year;
import java.util.Objects;
import java.util.concurrent.ExecutionException;

public final class YearlyDashboardPanel extends JPanel {

    private final LoadYearlyDashboardUseCase loadYearlyDashboardUseCase;
    private final JLabel yearLabel = new JLabel();
    private final JPanel summaryCardsPanel = new JPanel(new GridLayout(2, 4, 12, 12));
    private final DefaultTableModel tableModel = new DefaultTableModel(
            new Object[]{
                    "Month",
                    "Total Hours Worked",
                    "Total Hours Expected",
                    "Hours Over/Less",
                    "Paid Hours",
                    "Unpaid Hours",
                    "Weekday Hours",
                    "Weekend Hours",
                    "Entries",
                    "Missing Weekdays",
                    "Holidays",
                    "Weekend Work",
                    "Special Leave",
                    "Review Status"
            },
            0
    ) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };
    private final JTable monthTable = new JTable(tableModel);
    private final JTextArea detailsArea = new JTextArea(7, 40);

    private Year selectedYear = Year.now();
    private YearlyDashboard currentDashboard;

    public YearlyDashboardPanel(LoadYearlyDashboardUseCase loadYearlyDashboardUseCase) {
        this.loadYearlyDashboardUseCase = Objects.requireNonNull(loadYearlyDashboardUseCase, "loadYearlyDashboardUseCase cannot be null");
        buildLayout();
        reloadYear();
    }

    private void buildLayout() {
        setLayout(new BorderLayout(12, 12));
        setBorder(BorderFactory.createEmptyBorder(18, 18, 18, 18));

        add(buildHeader(), BorderLayout.NORTH);
        add(buildCenter(), BorderLayout.CENTER);
        add(buildFooter(), BorderLayout.SOUTH);
    }

    private JPanel buildHeader() {
        JPanel header = new JPanel(new BorderLayout(12, 8));

        JLabel title = new JLabel("Yearly Dashboard");
        title.setFont(title.getFont().deriveFont(Font.BOLD, 22f));

        JButton previousButton = new JButton("Previous Year");
        JButton thisYearButton = new JButton("This Year");
        JButton nextButton = new JButton("Next Year");
        JButton reloadButton = new JButton("Reload");
        JButton exportCsvButton = new JButton("Export CSV");
        JButton printableButton = new JButton("Printable Report");

        previousButton.addActionListener(event -> {
            selectedYear = selectedYear.minusYears(1);
            reloadYear();
        });
        thisYearButton.addActionListener(event -> {
            selectedYear = Year.now();
            reloadYear();
        });
        nextButton.addActionListener(event -> {
            selectedYear = selectedYear.plusYears(1);
            reloadYear();
        });
        reloadButton.addActionListener(event -> reloadYear());
        exportCsvButton.addActionListener(event -> exportCsv());
        printableButton.addActionListener(event -> savePrintableReport());

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        actions.add(previousButton);
        actions.add(thisYearButton);
        actions.add(nextButton);
        actions.add(reloadButton);
        actions.add(exportCsvButton);
        actions.add(printableButton);

        JPanel textPanel = new JPanel(new BorderLayout(4, 4));
        textPanel.add(title, BorderLayout.NORTH);
        textPanel.add(yearLabel, BorderLayout.CENTER);

        header.add(textPanel, BorderLayout.CENTER);
        header.add(actions, BorderLayout.EAST);
        return header;
    }

    private JPanel buildCenter() {
        JPanel center = new JPanel(new BorderLayout(12, 12));
        summaryCardsPanel.setBorder(BorderFactory.createEmptyBorder(0, 0, 8, 0));

        monthTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        monthTable.setAutoCreateRowSorter(true);
        TableSupport.configureStandardTable(monthTable);
        monthTable.getSelectionModel().addListSelectionListener(event -> {
            if (!event.getValueIsAdjusting()) {
                showSelectedMonthDetails();
            }
        });

        center.add(summaryCardsPanel, BorderLayout.NORTH);
        center.add(new JScrollPane(monthTable), BorderLayout.CENTER);
        return center;
    }

    private JPanel buildFooter() {
        JPanel footer = new JPanel(new BorderLayout(8, 8));
        detailsArea.setEditable(false);
        detailsArea.setLineWrap(true);
        detailsArea.setWrapStyleWord(true);
        TableSupport.adjustColumnWidthsLater(monthTable);
        detailsArea.setText("Select a month to view details. Missing weekdays and suspicious records are counted as review warnings.");

        footer.add(new JLabel("Month Details"), BorderLayout.NORTH);
        footer.add(new JScrollPane(detailsArea), BorderLayout.CENTER);
        return footer;
    }


    private void exportCsv() {
        CsvExportSupport.exportTable(this, monthTable, "workhour-yearly-dashboard-" + selectedYear.getValue() + ".csv");
    }

    private void savePrintableReport() {
        if (currentDashboard == null) {
            javax.swing.JOptionPane.showMessageDialog(this, "Load a yearly dashboard before saving a printable report.");
            return;
        }
        StringBuilder builder = new StringBuilder();
        var summary = currentDashboard.summary();
        builder.append("Year: ").append(currentDashboard.year().getValue()).append('\n');
        builder.append("Total Hours Worked: ").append(summary.totalHoursWorked().toDisplayText()).append('\n');
        builder.append("Total Hours Expected: ").append(summary.totalHoursExpected().toDisplayText()).append('\n');
        builder.append("Hours Over/Less: ").append(summary.hoursVarianceLabel()).append('\n');
        builder.append("Paid hours: ").append(summary.paidDuration().toDisplayText()).append('\n');
        builder.append("Unpaid hours: ").append(summary.unpaidDuration().toDisplayText()).append('\n');
        builder.append("Average weekly hours: ").append(summary.averageWeeklyDuration().toDisplayText()).append('\n');
        builder.append("Highest month: ").append(summary.highestMonthLabel()).append('\n');
        builder.append("Lowest month: ").append(summary.lowestMonthLabel()).append('\n');
        builder.append("Weekend worked days: ").append(summary.weekendWorkedCount()).append('\n');
        builder.append("Review warnings: ").append(summary.warningCount()).append("\n\n");
        builder.append(String.format("%-12s %-14s %-14s %-14s %-12s %-12s %-10s %-10s %-10s%n", "Month", "Worked", "Expected", "Over/Less", "Paid", "Unpaid", "Entries", "Missing", "Warnings"));
        builder.append("------------------------------------------------------------------------------------------\n");
        for (YearlyMonthSummary month : currentDashboard.months()) {
            builder.append(String.format("%-12s %-14s %-14s %-14s %-12s %-12s %-10d %-10d %-10d%n",
                    month.monthLabel(),
                    month.totalHoursWorked().toDisplayText(),
                    month.totalHoursExpected().toDisplayText(),
                    month.hoursVarianceLabel(),
                    month.paidDuration().toDisplayText(),
                    month.unpaidDuration().toDisplayText(),
                    month.entryCount(),
                    month.missingWeekdayCount(),
                    month.warningCount()));
        }
        ReportExportSupport.saveTextReport(this,
                "Yearly Dashboard " + currentDashboard.year().getValue(),
                builder.toString(),
                "workhour-yearly-dashboard-" + currentDashboard.year().getValue() + ".txt");
    }

    private void reloadYear() {
        yearLabel.setText("Loading " + selectedYear.getValue() + "...");
        detailsArea.setText("Loading yearly dashboard...");

        SwingWorker<YearlyDashboard, Void> worker = new SwingWorker<>() {
            @Override
            protected YearlyDashboard doInBackground() {
                return loadYearlyDashboardUseCase.execute(selectedYear);
            }

            @Override
            protected void done() {
                try {
                    currentDashboard = get();
                    renderDashboard(currentDashboard);
                } catch (InterruptedException exception) {
                    Thread.currentThread().interrupt();
                    detailsArea.setText("Yearly dashboard loading was interrupted.");
                } catch (ExecutionException exception) {
                    detailsArea.setText("Yearly dashboard loading failed: " + exception.getCause().getMessage());
                }
            }
        };
        worker.execute();
    }

    private void renderDashboard(YearlyDashboard dashboard) {
        yearLabel.setText("Year " + dashboard.year().getValue());
        renderSummaryCards(dashboard);
        renderMonthTable(dashboard);
        detailsArea.setText("Loaded yearly summary for " + dashboard.year().getValue() + ". Select a month to inspect its totals and warnings.");
    }

    private void renderSummaryCards(YearlyDashboard dashboard) {
        summaryCardsPanel.removeAll();
        var summary = dashboard.summary();
        summaryCardsPanel.add(new SummaryCard("Total Hours Worked", summary.totalHoursWorked().toDisplayText(), summary.entryCount() + " saved entries"));
        summaryCardsPanel.add(new SummaryCard("Total Hours Expected", summary.totalHoursExpected().toDisplayText(), summary.hoursVarianceLabel()));
        summaryCardsPanel.add(new SummaryCard("Paid Hours", summary.paidDuration().toDisplayText(), summary.paidPercentText() + " of total"));
        summaryCardsPanel.add(new SummaryCard("Unpaid Hours", summary.unpaidDuration().toDisplayText(), "Unpaid holiday duration"));
        summaryCardsPanel.add(new SummaryCard("Average / Week", summary.averageWeeklyDuration().toDisplayText(), "Rounded across 52 weeks"));
        summaryCardsPanel.add(new SummaryCard("Highest Month", summary.highestMonthLabel(), "By total hours"));
        summaryCardsPanel.add(new SummaryCard("Lowest Month", summary.lowestMonthLabel(), "By non-zero total hours"));
        summaryCardsPanel.add(new SummaryCard("Weekend Work", String.valueOf(summary.weekendWorkedCount()), "Approved weekend worked days"));
        summaryCardsPanel.add(new SummaryCard("Review Warnings", String.valueOf(summary.warningCount()), summary.missingWeekdayCount() + " missing weekdays"));
        summaryCardsPanel.revalidate();
        summaryCardsPanel.repaint();
    }

    private void renderMonthTable(YearlyDashboard dashboard) {
        tableModel.setRowCount(0);
        for (YearlyMonthSummary month : dashboard.months()) {
            tableModel.addRow(new Object[]{
                    month.monthLabel(),
                    month.totalHoursWorked().toDisplayText(),
                    month.totalHoursExpected().toDisplayText(),
                    month.hoursVarianceLabel(),
                    month.paidDuration().toDisplayText(),
                    month.unpaidDuration().toDisplayText(),
                    month.weekdayDuration().toDisplayText(),
                    month.weekendDuration().toDisplayText(),
                    month.entryCount(),
                    month.missingWeekdayCount(),
                    month.holidayCount(),
                    month.weekendWorkedCount(),
                    month.specialLeaveCount(),
                    month.reviewStatus()
            });
        }
        TableSupport.adjustColumnWidthsLater(monthTable);
    }

    private void showSelectedMonthDetails() {
        if (currentDashboard == null || monthTable.getSelectedRow() < 0) {
            return;
        }

        int modelRow = monthTable.convertRowIndexToModel(monthTable.getSelectedRow());
        if (modelRow < 0 || modelRow >= currentDashboard.months().size()) {
            return;
        }

        YearlyMonthSummary month = currentDashboard.months().get(modelRow);
        detailsArea.setText("""
                Month: %s
                Total Hours Worked: %s
                Total Hours Expected: %s
                Hours Over/Less: %s
                Paid hours: %s
                Unpaid hours: %s
                Weekday hours: %s
                Weekend hours: %s
                Saved entries: %d
                Missing weekdays: %d
                Holidays: %d
                Weekend worked days: %d
                Special leave days: %d
                Review warnings: %d
                """.formatted(
                month.monthLabel(),
                month.totalHoursWorked().toDisplayText(),
                month.totalHoursExpected().toDisplayText(),
                month.hoursVarianceLabel(),
                month.paidDuration().toDisplayText(),
                month.unpaidDuration().toDisplayText(),
                month.weekdayDuration().toDisplayText(),
                month.weekendDuration().toDisplayText(),
                month.entryCount(),
                month.missingWeekdayCount(),
                month.holidayCount(),
                month.weekendWorkedCount(),
                month.specialLeaveCount(),
                month.warningCount()
        ));
    }
}
