package com.workhour.ui.configuration;

import com.workhour.application.usecase.ApplyHolidayToTimesheetUseCase;
import com.workhour.application.usecase.DeactivateHolidayUseCase;
import com.workhour.application.usecase.LoadHolidaysUseCase;
import com.workhour.application.usecase.SaveHolidayUseCase;
import com.workhour.domain.configuration.Holiday;
import com.workhour.domain.model.DayType;
import com.workhour.domain.value.WorkDuration;

import com.workhour.ui.table.TableSupport;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.Font;
import java.time.LocalDate;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

public final class HolidayManagementPanel extends JPanel {
    private final LoadHolidaysUseCase loadUseCase;
    private final SaveHolidayUseCase saveUseCase;
    private final DeactivateHolidayUseCase deactivateUseCase;
    private final ApplyHolidayToTimesheetUseCase applyUseCase;

    private final JTextField dateField = new JTextField(LocalDate.now().toString(), 10);
    private final JTextField nameField = new JTextField("Paid Holiday", 16);
    private final JComboBox<DayType> dayTypeCombo = new JComboBox<>(DayType.values());
    private final JTextField paidDurationField = new JTextField("8:00", 6);
    private final JTextField tagsField = new JTextField("Paid Holiday", 22);
    private final JTextField notesField = new JTextField("Configured holiday", 26);
    private final DefaultTableModel tableModel = new DefaultTableModel(new Object[]{"Date", "Name", "Day Type", "Paid Duration", "Tags", "Notes", "ID"}, 0) {
        @Override public boolean isCellEditable(int row, int column) { return false; }
    };
    private final JTable table = new JTable(tableModel);

    public HolidayManagementPanel(
            LoadHolidaysUseCase loadUseCase,
            SaveHolidayUseCase saveUseCase,
            DeactivateHolidayUseCase deactivateUseCase,
            ApplyHolidayToTimesheetUseCase applyUseCase
    ) {
        this.loadUseCase = Objects.requireNonNull(loadUseCase, "loadUseCase cannot be null");
        this.saveUseCase = Objects.requireNonNull(saveUseCase, "saveUseCase cannot be null");
        this.deactivateUseCase = Objects.requireNonNull(deactivateUseCase, "deactivateUseCase cannot be null");
        this.applyUseCase = Objects.requireNonNull(applyUseCase, "applyUseCase cannot be null");
        buildLayout();
        reloadHolidays();
    }

    private void buildLayout() {
        setLayout(new BorderLayout(12, 12));
        setBorder(BorderFactory.createEmptyBorder(18, 18, 18, 18));

        JLabel title = new JLabel("Holiday Management");
        title.setFont(title.getFont().deriveFont(Font.BOLD, 22f));
        JLabel help = new JLabel("Configure paid holidays, unpaid holidays, fatherhood leave, gift leave, sick leave, and weekend exceptions.");

        dayTypeCombo.setSelectedItem(DayType.PAID_HOLIDAY);
        table.setAutoCreateRowSorter(true);
        TableSupport.configureStandardTable(table);

        JButton saveButton = new JButton("Add / Update Holiday");
        JButton applyButton = new JButton("Apply Selected To Timesheet");
        JButton deactivateButton = new JButton("Deactivate Selected");
        JButton reloadButton = new JButton("Reload");

        saveButton.addActionListener(event -> saveHoliday());
        applyButton.addActionListener(event -> applySelectedToTimesheet());
        deactivateButton.addActionListener(event -> deactivateSelected());
        reloadButton.addActionListener(event -> reloadHolidays());

        JPanel form = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        form.add(new JLabel("Date"));
        form.add(dateField);
        form.add(new JLabel("Name"));
        form.add(nameField);
        form.add(new JLabel("Day Type"));
        form.add(dayTypeCombo);
        form.add(new JLabel("Paid Hours"));
        form.add(paidDurationField);
        form.add(new JLabel("Tags"));
        form.add(tagsField);
        form.add(new JLabel("Notes"));
        form.add(notesField);
        form.add(saveButton);
        form.add(applyButton);
        form.add(deactivateButton);
        form.add(reloadButton);

        JPanel header = new JPanel(new BorderLayout(8, 8));
        header.add(title, BorderLayout.NORTH);
        header.add(help, BorderLayout.CENTER);
        header.add(form, BorderLayout.SOUTH);

        add(header, BorderLayout.NORTH);
        add(new JScrollPane(table), BorderLayout.CENTER);
    }

    private void saveHoliday() {
        try {
            Holiday holiday = buildHolidayFromForm(selectedIdOrNew());
            saveUseCase.execute(holiday);
            reloadHolidays();
        } catch (Exception exception) {
            JOptionPane.showMessageDialog(this, exception.getMessage(), "Holiday save error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void applySelectedToTimesheet() {
        int selected = table.getSelectedRow();
        if (selected < 0) {
            JOptionPane.showMessageDialog(this, "Select a holiday first.");
            return;
        }
        try {
            int modelRow = table.convertRowIndexToModel(selected);
            Holiday holiday = new Holiday(
                    UUID.fromString(tableModel.getValueAt(modelRow, 6).toString()),
                    LocalDate.parse(tableModel.getValueAt(modelRow, 0).toString()),
                    tableModel.getValueAt(modelRow, 1).toString(),
                    DayType.valueOf(tableModel.getValueAt(modelRow, 2).toString()),
                    WorkDuration.parseHoursMinutes(tableModel.getValueAt(modelRow, 3).toString()),
                    Holiday.parseTags(tableModel.getValueAt(modelRow, 4).toString()),
                    tableModel.getValueAt(modelRow, 5).toString(),
                    true
            );
            applyUseCase.execute(holiday);
            JOptionPane.showMessageDialog(this, "Holiday was applied to the final timesheet. If the date already existed, it was stored as a newer version.");
        } catch (Exception exception) {
            JOptionPane.showMessageDialog(this, exception.getMessage(), "Apply holiday error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void deactivateSelected() {
        int selected = table.getSelectedRow();
        if (selected < 0) {
            JOptionPane.showMessageDialog(this, "Select a holiday first.");
            return;
        }
        int modelRow = table.convertRowIndexToModel(selected);
        UUID id = UUID.fromString(tableModel.getValueAt(modelRow, 6).toString());
        int confirm = JOptionPane.showConfirmDialog(this, "Deactivate selected holiday? Existing work entries are not deleted.", "Confirm", JOptionPane.YES_NO_OPTION);
        if (confirm != JOptionPane.YES_OPTION) {
            return;
        }
        try {
            deactivateUseCase.execute(id);
            reloadHolidays();
        } catch (Exception exception) {
            JOptionPane.showMessageDialog(this, exception.getMessage(), "Holiday deactivate error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private Holiday buildHolidayFromForm(UUID id) {
        Set<String> tags = Holiday.parseTags(tagsField.getText());
        return new Holiday(
                id,
                LocalDate.parse(dateField.getText().trim()),
                nameField.getText(),
                (DayType) dayTypeCombo.getSelectedItem(),
                WorkDuration.parseHoursMinutes(paidDurationField.getText().trim()),
                tags,
                notesField.getText(),
                true
        );
    }

    private UUID selectedIdOrNew() {
        int selected = table.getSelectedRow();
        if (selected < 0) {
            return UUID.randomUUID();
        }
        int modelRow = table.convertRowIndexToModel(selected);
        Object value = tableModel.getValueAt(modelRow, 6);
        if (value == null || value.toString().isBlank()) {
            return UUID.randomUUID();
        }
        return UUID.fromString(value.toString());
    }

    private void reloadHolidays() {
        tableModel.setRowCount(0);
        for (Holiday holiday : loadUseCase.execute()) {
            tableModel.addRow(new Object[]{
                    holiday.holidayDate(),
                    holiday.name(),
                    holiday.dayType(),
                    holiday.paidDuration().toDisplayText(),
                    holiday.serializedTags(),
                    holiday.notes(),
                    holiday.id()
            });
        }
    }
}
