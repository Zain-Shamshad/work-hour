package com.workhour.ui.dashboard;

import com.workhour.application.dashboard.DashboardSummary;
import com.workhour.application.usecase.LoadDashboardSummaryUseCase;
import com.workhour.ui.charts.ComparisonBarChartPanel;
import com.workhour.ui.components.SummaryCard;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.SwingWorker;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Font;
import java.awt.GridLayout;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.ExecutionException;

public final class DashboardPanel extends JPanel {
    private final LoadDashboardSummaryUseCase loadDashboardSummaryUseCase;
    private final Runnable openWeeklyAction;
    private final Runnable openMonthlyAction;
    private final Runnable openPayrollAction;
    private final JPanel cards = new JPanel(new GridLayout(2, 4, 12, 12));
    private final JPanel calendarGrid = new JPanel(new GridLayout(0, 7, 6, 6));
    private final JPanel quickActions = new JPanel(new GridLayout(0, 1, 8, 8));
    private final ComparisonBarChartPanel chartPanel = new ComparisonBarChartPanel();
    private final JLabel statusLabel = new JLabel("Loading dashboard...");

    public DashboardPanel(LoadDashboardSummaryUseCase loadDashboardSummaryUseCase) {
        this(loadDashboardSummaryUseCase, null, null, null);
    }

    public DashboardPanel(
            LoadDashboardSummaryUseCase loadDashboardSummaryUseCase,
            Runnable openWeeklyAction,
            Runnable openMonthlyAction,
            Runnable openPayrollAction
    ) {
        super(new BorderLayout(12, 12));
        this.loadDashboardSummaryUseCase = Objects.requireNonNull(loadDashboardSummaryUseCase, "loadDashboardSummaryUseCase cannot be null");
        this.openWeeklyAction = openWeeklyAction;
        this.openMonthlyAction = openMonthlyAction;
        this.openPayrollAction = openPayrollAction;
        buildLayout();
        reload();
    }

    private void buildLayout() {
        setBorder(BorderFactory.createEmptyBorder(18, 18, 18, 18));
        JLabel title = new JLabel("Dashboard");
        title.setFont(title.getFont().deriveFont(Font.BOLD, 22f));
        JLabel description = new JLabel("Profile overview, expected-vs-worked targets, visual trends, calendar exploration, and quick actions.");
        JButton reloadButton = new JButton("Reload");
        reloadButton.addActionListener(event -> reload());
        JPanel header = new JPanel(new BorderLayout(8, 8));
        JPanel headerText = new JPanel(new GridLayout(0, 1, 0, 4));
        headerText.add(title);
        headerText.add(description);
        header.add(headerText, BorderLayout.CENTER);
        header.add(reloadButton, BorderLayout.EAST);
        add(header, BorderLayout.NORTH);

        JPanel body = new JPanel(new BorderLayout(12, 12));
        body.add(section("1. Current Profile Summary", cards), BorderLayout.NORTH);

        JPanel middle = new JPanel(new GridLayout(1, 2, 12, 12));
        middle.add(section("2. Calendar Explorer", calendarGrid));
        middle.add(section("3. Graphical Performance View", chartPanel));
        body.add(middle, BorderLayout.CENTER);

        JPanel bottom = new JPanel(new GridLayout(1, 2, 12, 12));
        bottom.add(section("4. Quick Actions", quickActions));
        bottom.add(section("5. Performance Awareness", performanceNotes()));
        body.add(bottom, BorderLayout.SOUTH);

        add(new JScrollPane(body), BorderLayout.CENTER);
        add(statusLabel, BorderLayout.SOUTH);
    }

    private JPanel section(String title, java.awt.Component component) {
        JPanel panel = new JPanel(new BorderLayout(8, 8));
        panel.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createTitledBorder(title),
                BorderFactory.createEmptyBorder(8, 8, 8, 8)
        ));
        panel.add(component, BorderLayout.CENTER);
        return panel;
    }

    private JPanel performanceNotes() {
        JPanel panel = new JPanel(new GridLayout(0, 1, 4, 4));
        panel.add(new JLabel("• Imports and report calculations use SwingWorker to keep the UI responsive."));
        panel.add(new JLabel("• Tables auto-size only a capped sample of rows to avoid slow rendering on large datasets."));
        panel.add(new JLabel("• Payroll calculations use date ranges and profile-scoped database queries."));
        panel.add(new JLabel("• Attachments store file references instead of copying large files into the database."));
        return panel;
    }

    private void reload() {
        statusLabel.setText("Loading dashboard...");
        SwingWorker<DashboardSummary, Void> worker = new SwingWorker<>() {
            @Override protected DashboardSummary doInBackground() { return loadDashboardSummaryUseCase.execute(LocalDate.now()); }
            @Override protected void done() {
                try {
                    render(get());
                } catch (InterruptedException exception) {
                    Thread.currentThread().interrupt();
                    statusLabel.setText("Dashboard loading was interrupted.");
                } catch (ExecutionException exception) {
                    statusLabel.setText("Dashboard loading failed: " + exception.getCause().getMessage());
                }
            }
        };
        worker.execute();
    }

    private void render(DashboardSummary summary) {
        renderCards(summary);
        renderCalendar(summary);
        renderChart(summary);
        renderQuickActions(summary);
        statusLabel.setText("Dashboard loaded for " + summary.profileName() + ". Expected/day: " + summary.expectedPerWorkDay().toDisplayText());
    }

    private void renderCards(DashboardSummary summary) {
        cards.removeAll();
        cards.add(new SummaryCard("Profile", summary.profileName(), summary.employeeCode().isBlank() ? summary.profileRole() : summary.employeeCode() + " • " + summary.profileRole()));
        cards.add(new SummaryCard("Expected / Day", summary.expectedPerWorkDay().toDisplayText(), "Set per profile in Profiles screen"));
        cards.add(new SummaryCard("Week Hours Worked", summary.weekWorked().toDisplayText(), "Expected " + summary.weekExpected().toDisplayText() + " | " + summary.weekVariance()));
        cards.add(new SummaryCard("Month Hours Worked", summary.monthWorked().toDisplayText(), "Expected " + summary.monthExpected().toDisplayText() + " | " + summary.monthVariance()));
        cards.add(new SummaryCard("Year Hours Worked", summary.yearWorked().toDisplayText(), "Expected " + summary.yearExpected().toDisplayText() + " | " + summary.yearVariance()));
        cards.add(new SummaryCard("Calculated Pay", money(summary, summary.monthPay()), "Current month"));
        cards.add(new SummaryCard("Expected Pay", money(summary, summary.monthExpectedPay()), "Based on expected profile hours"));
        cards.add(new SummaryCard("Pay Over/Less", summary.payVariance(), "Calculated minus expected pay"));
        cards.revalidate();
        cards.repaint();
    }

    private void renderCalendar(DashboardSummary summary) {
        calendarGrid.removeAll();
        for (String day : List.of("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")) {
            JLabel label = new JLabel(day, JLabel.CENTER);
            label.setFont(label.getFont().deriveFont(Font.BOLD));
            calendarGrid.add(label);
        }
        for (DashboardSummary.DayCell cell : summary.monthCells()) {
            JLabel label = new JLabel("<html><center>" + cell.date().getDayOfMonth() + "<br>" + cell.worked().toDisplayText() + "</center></html>", JLabel.CENTER);
            label.setOpaque(true);
            label.setBorder(BorderFactory.createEmptyBorder(6, 6, 6, 6));
            if (!cell.currentMonth()) {
                label.setForeground(new Color(130, 130, 130));
                label.setBackground(new Color(120, 120, 120, 35));
            } else if (cell.hasEntry()) {
                label.setBackground(new Color(60, 150, 90, 80));
            } else if (cell.expectedWorkDay()) {
                label.setBackground(new Color(220, 120, 60, 70));
            } else {
                label.setBackground(new Color(120, 120, 120, 45));
            }
            label.setToolTipText(cell.date() + " worked " + cell.worked().toDisplayText());
            calendarGrid.add(label);
        }
        calendarGrid.revalidate();
        calendarGrid.repaint();
    }

    private void renderChart(DashboardSummary summary) {
        chartPanel.setData("Last 6 Months: Worked vs Expected", summary.lastMonthPoints().stream()
                .map(point -> new ComparisonBarChartPanel.BarPoint(point.label(), point.worked().totalMinutes(), point.expected().totalMinutes()))
                .toList());
    }

    private void renderQuickActions(DashboardSummary summary) {
        quickActions.removeAll();
        quickActions.add(new JLabel("Today: " + summary.today() + " — " + summary.todayStatus()));
        JButton weeklyButton = new JButton(summary.todayHasEntry() ? "Open Weekly Timesheet" : "Add / Review Today's Time");
        weeklyButton.addActionListener(event -> { if (openWeeklyAction != null) openWeeklyAction.run(); });
        JButton calendarButton = new JButton("Open Monthly Calendar");
        calendarButton.addActionListener(event -> { if (openMonthlyAction != null) openMonthlyAction.run(); });
        JButton payrollButton = new JButton("Calculate Payroll / Lost-Earned Report");
        payrollButton.addActionListener(event -> { if (openPayrollAction != null) openPayrollAction.run(); });
        weeklyButton.setEnabled(openWeeklyAction != null);
        calendarButton.setEnabled(openMonthlyAction != null);
        payrollButton.setEnabled(openPayrollAction != null);
        quickActions.add(weeklyButton);
        quickActions.add(calendarButton);
        quickActions.add(payrollButton);
        if (!summary.todayExpectedWorkDay()) {
            quickActions.add(new JLabel("Weekend/non-workday: add an exception only if you actually worked."));
        }
        quickActions.revalidate();
        quickActions.repaint();
    }

    private String money(DashboardSummary summary, java.math.BigDecimal amount) {
        return summary.displayCurrency().getCurrencyCode() + " " + amount.toPlainString();
    }
}
