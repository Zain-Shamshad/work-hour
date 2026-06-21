package com.workhour.ui.calendar;

import com.workhour.application.calendar.MonthlyCalendar;
import com.workhour.application.calendar.MonthlyCalendarDay;
import com.workhour.application.usecase.LoadMonthlyCalendarUseCase;
import com.workhour.ui.export.ReportExportSupport;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.SwingConstants;
import javax.swing.SwingWorker;
import javax.swing.JFileChooser;
import javax.swing.JOptionPane;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.concurrent.ExecutionException;
import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

public final class MonthlyCalendarPanel extends JPanel {

    private static final DateTimeFormatter MONTH_FORMATTER = DateTimeFormatter.ofPattern("MMMM yyyy");
    private static final List<DayOfWeek> DISPLAY_DAYS = List.of(
            DayOfWeek.MONDAY,
            DayOfWeek.TUESDAY,
            DayOfWeek.WEDNESDAY,
            DayOfWeek.THURSDAY,
            DayOfWeek.FRIDAY,
            DayOfWeek.SATURDAY,
            DayOfWeek.SUNDAY
    );

    private final LoadMonthlyCalendarUseCase loadMonthlyCalendarUseCase;
    private final JPanel calendarGrid = new JPanel(new GridLayout(0, 7, 8, 8));
    private final JLabel monthLabel = new JLabel();
    private final JLabel summaryLabel = new JLabel(" ");
    private final JTextArea detailsArea = new JTextArea(6, 40);

    private YearMonth selectedMonth = YearMonth.now();
    private MonthlyCalendar currentCalendar;

    public MonthlyCalendarPanel(LoadMonthlyCalendarUseCase loadMonthlyCalendarUseCase) {
        this.loadMonthlyCalendarUseCase = Objects.requireNonNull(loadMonthlyCalendarUseCase, "loadMonthlyCalendarUseCase cannot be null");
        buildLayout();
        reloadMonth();
    }

    private void buildLayout() {
        setLayout(new BorderLayout(12, 12));
        setBorder(BorderFactory.createEmptyBorder(18, 18, 18, 18));

        add(buildHeader(), BorderLayout.NORTH);
        add(buildCalendarPanel(), BorderLayout.CENTER);
        add(buildFooter(), BorderLayout.SOUTH);
    }

    private JPanel buildHeader() {
        JPanel header = new JPanel(new BorderLayout(12, 8));

        JLabel title = new JLabel("Monthly Calendar");
        title.setFont(title.getFont().deriveFont(Font.BOLD, 22f));

        JButton previousButton = new JButton("Previous Month");
        JButton thisMonthButton = new JButton("This Month");
        JButton nextButton = new JButton("Next Month");
        JButton reloadButton = new JButton("Reload");
        JButton exportCsvButton = new JButton("Export CSV");
        JButton printableButton = new JButton("Printable Report");

        previousButton.addActionListener(event -> {
            selectedMonth = selectedMonth.minusMonths(1);
            reloadMonth();
        });
        thisMonthButton.addActionListener(event -> {
            selectedMonth = YearMonth.now();
            reloadMonth();
        });
        nextButton.addActionListener(event -> {
            selectedMonth = selectedMonth.plusMonths(1);
            reloadMonth();
        });
        reloadButton.addActionListener(event -> reloadMonth());
        exportCsvButton.addActionListener(event -> exportCsv());
        printableButton.addActionListener(event -> savePrintableReport());

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        actions.add(previousButton);
        actions.add(thisMonthButton);
        actions.add(nextButton);
        actions.add(reloadButton);
        actions.add(exportCsvButton);
        actions.add(printableButton);

        JPanel textPanel = new JPanel(new BorderLayout(4, 4));
        textPanel.add(title, BorderLayout.NORTH);
        textPanel.add(monthLabel, BorderLayout.CENTER);

        header.add(textPanel, BorderLayout.CENTER);
        header.add(actions, BorderLayout.EAST);
        return header;
    }

    private JScrollPane buildCalendarPanel() {
        calendarGrid.setBorder(BorderFactory.createEmptyBorder(4, 4, 4, 4));
        return new JScrollPane(calendarGrid);
    }

    private JPanel buildFooter() {
        JPanel footer = new JPanel(new BorderLayout(8, 8));
        detailsArea.setEditable(false);
        detailsArea.setLineWrap(true);
        detailsArea.setWrapStyleWord(true);
        detailsArea.setText("Select a day to view details. Missing weekdays and unusual weekend/pay-leave cases are highlighted for review.");

        footer.add(summaryLabel, BorderLayout.NORTH);
        footer.add(new JScrollPane(detailsArea), BorderLayout.CENTER);
        return footer;
    }


    private void exportCsv() {
        if (currentCalendar == null) {
            JOptionPane.showMessageDialog(this, "Load a month before exporting.");
            return;
        }
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("Export Monthly Calendar CSV");
        chooser.setFileFilter(new FileNameExtensionFilter("CSV files", "csv"));
        chooser.setSelectedFile(Path.of("workhour-monthly-calendar-" + currentCalendar.month() + ".csv").toFile());
        if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) {
            return;
        }
        Path target = ensureCsvExtension(chooser.getSelectedFile().toPath());
        try {
            Files.createDirectories(target.toAbsolutePath().normalize().getParent());
            try (BufferedWriter writer = Files.newBufferedWriter(target, StandardCharsets.UTF_8)) {
                writer.write("Date,Day,Day Type,Duration,Tags,Notes,Status,Warning");
                writer.newLine();
                for (MonthlyCalendarDay day : currentCalendar.days()) {
                    writer.write(csv(day.date())); writer.write(',');
                    writer.write(csv(day.date().getDayOfWeek())); writer.write(',');
                    writer.write(csv(day.dayType())); writer.write(',');
                    writer.write(csv(day.duration().toDisplayText())); writer.write(',');
                    writer.write(csv(day.tags())); writer.write(',');
                    writer.write(csv(day.notes())); writer.write(',');
                    writer.write(csv(day.shortStatusText())); writer.write(',');
                    writer.write(csv(day.warning() ? "YES" : "NO"));
                    writer.newLine();
                }
            }
            JOptionPane.showMessageDialog(this, "CSV exported successfully:\n" + target);
        } catch (IOException exception) {
            JOptionPane.showMessageDialog(this, "CSV export failed: " + exception.getMessage(), "Export error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void savePrintableReport() {
        if (currentCalendar == null) {
            JOptionPane.showMessageDialog(this, "Load a month before saving a printable report.");
            return;
        }
        StringBuilder builder = new StringBuilder();
        builder.append("Month: ").append(currentCalendar.month().format(MONTH_FORMATTER)).append('\n');
        builder.append(currentCalendar.summary().displayText()).append("\n\n");
        for (MonthlyCalendarDay day : currentCalendar.days()) {
            builder.append(day.date()).append(" ")
                    .append(day.date().getDayOfWeek()).append(" | ")
                    .append(day.dayType()).append(" | ")
                    .append(day.duration().toDisplayText()).append(" | ")
                    .append(day.tags()).append(" | ")
                    .append(day.notes()).append(day.warning() ? " | NEEDS REVIEW" : "")
                    .append('\n');
        }
        ReportExportSupport.saveTextReport(this,
                "Monthly Calendar " + currentCalendar.month().format(MONTH_FORMATTER),
                builder.toString(),
                "workhour-monthly-calendar-" + currentCalendar.month() + ".txt");
    }

    private static Path ensureCsvExtension(Path path) {
        return path.getFileName().toString().toLowerCase().endsWith(".csv") ? path : path.resolveSibling(path.getFileName() + ".csv");
    }

    private static String csv(Object value) {
        String text = value == null ? "" : value.toString();
        boolean quote = text.contains(",") || text.contains("\n") || text.contains("\r") || text.contains("\"");
        text = text.replace("\"", "\"\"");
        return quote ? "\"" + text + "\"" : text;
    }

    private void reloadMonth() {
        detailsArea.setText("Loading monthly calendar...");

        SwingWorker<MonthlyCalendar, Void> worker = new SwingWorker<>() {
            @Override
            protected MonthlyCalendar doInBackground() {
                return loadMonthlyCalendarUseCase.execute(selectedMonth);
            }

            @Override
            protected void done() {
                try {
                    MonthlyCalendar calendar = get();
                    currentCalendar = calendar;
                    renderCalendar(calendar);
                    monthLabel.setText(calendar.month().format(MONTH_FORMATTER));
                    summaryLabel.setText(calendar.summary().displayText());
                    detailsArea.setText("Loaded " + calendar.days().size() + " days for " + calendar.month().format(MONTH_FORMATTER) + ". Select any day to inspect its entry, tags, notes, and review status.");
                } catch (InterruptedException exception) {
                    Thread.currentThread().interrupt();
                    detailsArea.setText("Monthly calendar loading was interrupted.");
                } catch (ExecutionException exception) {
                    detailsArea.setText("Monthly calendar loading failed: " + exception.getCause().getMessage());
                }
            }
        };
        worker.execute();
    }

    private void renderCalendar(MonthlyCalendar calendar) {
        calendarGrid.removeAll();
        addDayHeaders();

        LocalDate firstDay = calendar.month().atDay(1);
        int leadingBlankCells = DISPLAY_DAYS.indexOf(firstDay.getDayOfWeek());
        for (int i = 0; i < leadingBlankCells; i++) {
            calendarGrid.add(new EmptyCalendarCell());
        }

        for (MonthlyCalendarDay day : calendar.days()) {
            CalendarDayCell cell = new CalendarDayCell(day);
            cell.addActionListener(event -> detailsArea.setText(day.detailsText()));
            calendarGrid.add(cell);
        }

        int usedCells = 7 + leadingBlankCells + calendar.days().size();
        int remainder = usedCells % 7;
        if (remainder != 0) {
            for (int i = remainder; i < 7; i++) {
                calendarGrid.add(new EmptyCalendarCell());
            }
        }

        calendarGrid.revalidate();
        calendarGrid.repaint();
    }

    private void addDayHeaders() {
        for (DayOfWeek dayOfWeek : DISPLAY_DAYS) {
            JLabel label = new JLabel(dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.ENGLISH), SwingConstants.CENTER);
            label.setFont(label.getFont().deriveFont(Font.BOLD, 13f));
            label.setBorder(BorderFactory.createEmptyBorder(6, 4, 6, 4));
            calendarGrid.add(label);
        }
    }

    private static final class EmptyCalendarCell extends JPanel {
        private EmptyCalendarCell() {
            setBorder(BorderFactory.createEmptyBorder(18, 18, 18, 18));
        }
    }

    private static final class CalendarDayCell extends JButton {

        private CalendarDayCell(MonthlyCalendarDay day) {
            super(toHtml(day));
            setHorizontalAlignment(SwingConstants.LEFT);
            setVerticalAlignment(SwingConstants.TOP);
            setFocusPainted(false);
            setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createLineBorder(borderColor(day)),
                    BorderFactory.createEmptyBorder(8, 8, 8, 8)
            ));
            setToolTipText(day.detailsText().replace(System.lineSeparator(), " | "));
        }

        private static String toHtml(MonthlyCalendarDay day) {
            StringBuilder builder = new StringBuilder("<html><div style='width:135px;'>");
            builder.append("<b>").append(day.date().getDayOfMonth()).append("</b>");
            builder.append(" &nbsp; <span>").append(day.shortStatusText()).append("</span><br>");
            builder.append("<small>").append(day.dayType().name().replace('_', ' ')).append("</small>");
            if (!day.tags().isBlank()) {
                builder.append("<br><small>Tags: ").append(escapeHtml(day.tags())).append("</small>");
            }
            if (day.warning()) {
                builder.append("<br><small>Needs review</small>");
            }
            builder.append("</div></html>");
            return builder.toString();
        }

        private static Color borderColor(MonthlyCalendarDay day) {
            if (day.warning()) {
                return new Color(217, 125, 0);
            }
            if (day.paidLeave()) {
                return new Color(70, 140, 90);
            }
            if (day.weekend() && day.duration().totalMinutes() > 0) {
                return new Color(110, 110, 190);
            }
            if (day.weekend()) {
                return new Color(155, 155, 155);
            }
            if (day.existingEntry()) {
                return new Color(80, 130, 190);
            }
            return new Color(190, 190, 190);
        }

        private static String escapeHtml(String value) {
            return value.replace("&", "&amp;")
                    .replace("<", "&lt;")
                    .replace(">", "&gt;")
                    .replace("\"", "&quot;")
                    .replace("'", "&#39;");
        }
    }
}
