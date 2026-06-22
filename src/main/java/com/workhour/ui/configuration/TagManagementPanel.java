package com.workhour.ui.configuration;

import com.workhour.application.usecase.DeactivateWorkTagUseCase;
import com.workhour.application.usecase.LoadWorkTagsUseCase;
import com.workhour.application.usecase.SaveWorkTagUseCase;
import com.workhour.domain.configuration.WorkTag;
import com.workhour.domain.model.DayType;

import com.workhour.ui.table.TableSupport;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JCheckBox;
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
import java.math.BigDecimal;
import java.util.Objects;
import java.util.UUID;

public final class TagManagementPanel extends JPanel {
    private final LoadWorkTagsUseCase loadUseCase;
    private final SaveWorkTagUseCase saveUseCase;
    private final DeactivateWorkTagUseCase deactivateUseCase;

    private final JTextField nameField = new JTextField("Company Event", 16);
    private final JComboBox<DayType> dayTypeCombo = new JComboBox<>(DayType.values());
    private final JCheckBox paidCheck = new JCheckBox("Paid", true);
    private final JTextField multiplierField = new JTextField("1.00", 5);
    private final JTextField colorField = new JTextField("#607D8B", 8);
    private final JTextField notesField = new JTextField("Custom tag", 24);
    private final DefaultTableModel tableModel = new DefaultTableModel(new Object[]{"Name", "Default Day Type", "Paid", "Multiplier", "Color", "Notes", "ID"}, 0) {
        @Override public boolean isCellEditable(int row, int column) { return false; }
    };
    private final JTable table = new JTable(tableModel);

    public TagManagementPanel(LoadWorkTagsUseCase loadUseCase, SaveWorkTagUseCase saveUseCase, DeactivateWorkTagUseCase deactivateUseCase) {
        this.loadUseCase = Objects.requireNonNull(loadUseCase, "loadUseCase cannot be null");
        this.saveUseCase = Objects.requireNonNull(saveUseCase, "saveUseCase cannot be null");
        this.deactivateUseCase = Objects.requireNonNull(deactivateUseCase, "deactivateUseCase cannot be null");
        buildLayout();
        reloadTags();
    }

    private void buildLayout() {
        setLayout(new BorderLayout(12, 12));
        setBorder(BorderFactory.createEmptyBorder(18, 18, 18, 18));

        JLabel title = new JLabel("Tag Management");
        title.setFont(title.getFont().deriveFont(Font.BOLD, 22f));
        JLabel help = new JLabel("Manage flexible tags used by imports, weekly edits, reports, and payroll multipliers.");

        dayTypeCombo.setSelectedItem(DayType.CUSTOM_TAGGED_DAY);
        table.setAutoCreateRowSorter(true);
        TableSupport.configureStandardTable(table);

        JButton saveButton = new JButton("Add / Update Tag");
        JButton deactivateButton = new JButton("Deactivate Selected");
        JButton reloadButton = new JButton("Reload");

        saveButton.addActionListener(event -> saveTag());
        deactivateButton.addActionListener(event -> deactivateSelected());
        reloadButton.addActionListener(event -> reloadTags());

        JPanel form = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        form.add(new JLabel("Name"));
        form.add(nameField);
        form.add(new JLabel("Day Type"));
        form.add(dayTypeCombo);
        form.add(paidCheck);
        form.add(new JLabel("Multiplier"));
        form.add(multiplierField);
        form.add(new JLabel("Color"));
        form.add(colorField);
        form.add(new JLabel("Notes"));
        form.add(notesField);
        form.add(saveButton);
        form.add(deactivateButton);
        form.add(reloadButton);

        JPanel header = new JPanel(new BorderLayout(8, 8));
        header.add(title, BorderLayout.NORTH);
        header.add(help, BorderLayout.CENTER);
        header.add(form, BorderLayout.SOUTH);

        add(header, BorderLayout.NORTH);
        add(new JScrollPane(table), BorderLayout.CENTER);
    }

    private void saveTag() {
        try {
            WorkTag tag = new WorkTag(
                    selectedIdOrNew(),
                    nameField.getText(),
                    (DayType) dayTypeCombo.getSelectedItem(),
                    paidCheck.isSelected(),
                    new BigDecimal(multiplierField.getText().trim()),
                    colorField.getText(),
                    notesField.getText(),
                    true
            );
            saveUseCase.execute(tag);
            reloadTags();
        } catch (Exception exception) {
            JOptionPane.showMessageDialog(this, exception.getMessage(), "Tag save error", JOptionPane.ERROR_MESSAGE);
        }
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

    private void deactivateSelected() {
        int selected = table.getSelectedRow();
        if (selected < 0) {
            JOptionPane.showMessageDialog(this, "Select a tag first.");
            return;
        }
        int modelRow = table.convertRowIndexToModel(selected);
        UUID id = UUID.fromString(tableModel.getValueAt(modelRow, 6).toString());
        int confirm = JOptionPane.showConfirmDialog(this, "Deactivate selected tag? Existing work entries keep their text tag.", "Confirm", JOptionPane.YES_NO_OPTION);
        if (confirm != JOptionPane.YES_OPTION) {
            return;
        }
        try {
            deactivateUseCase.execute(id);
            reloadTags();
        } catch (Exception exception) {
            JOptionPane.showMessageDialog(this, exception.getMessage(), "Tag deactivate error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void reloadTags() {
        tableModel.setRowCount(0);
        for (WorkTag tag : loadUseCase.execute()) {
            tableModel.addRow(new Object[]{
                    tag.name(),
                    tag.defaultDayType(),
                    tag.paidByDefault() ? "Yes" : "No",
                    tag.payMultiplier().toPlainString(),
                    tag.colorHex(),
                    tag.notes(),
                    tag.id()
            });
        }
    }
}
