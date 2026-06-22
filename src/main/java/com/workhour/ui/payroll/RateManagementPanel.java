package com.workhour.ui.payroll;

import com.workhour.application.usecase.LoadRatePeriodsUseCase;
import com.workhour.application.usecase.SaveRatePeriodUseCase;
import com.workhour.domain.payroll.RatePeriod;

import com.workhour.ui.table.TableSupport;

import javax.swing.BorderFactory;
import javax.swing.JButton;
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
import java.time.LocalDate;
import java.util.Currency;
import java.util.Objects;
import java.util.UUID;

public final class RateManagementPanel extends JPanel {
    private final LoadRatePeriodsUseCase loadRatePeriodsUseCase;
    private final SaveRatePeriodUseCase saveRatePeriodUseCase;
    private final JTextField effectiveFromField = new JTextField(LocalDate.now().withDayOfYear(1).toString(), 10);
    private final JTextField effectiveToField = new JTextField("", 10);
    private final JTextField hourlyRateField = new JTextField("27.00", 8);
    private final JTextField currencyField = new JTextField("USD", 4);
    private final JTextField notesField = new JTextField("Default yearly rate", 24);
    private final DefaultTableModel tableModel = new DefaultTableModel(new Object[]{"From", "To", "Rate", "Currency", "Notes", "ID"}, 0) {
        @Override public boolean isCellEditable(int row, int column) { return false; }
    };

    public RateManagementPanel(LoadRatePeriodsUseCase loadRatePeriodsUseCase, SaveRatePeriodUseCase saveRatePeriodUseCase) {
        this.loadRatePeriodsUseCase = Objects.requireNonNull(loadRatePeriodsUseCase, "loadRatePeriodsUseCase cannot be null");
        this.saveRatePeriodUseCase = Objects.requireNonNull(saveRatePeriodUseCase, "saveRatePeriodUseCase cannot be null");
        buildLayout(); reloadRates();
    }

    private void buildLayout() {
        setLayout(new BorderLayout(12, 12)); setBorder(BorderFactory.createEmptyBorder(18, 18, 18, 18));
        JLabel title = new JLabel("Hourly Rates"); title.setFont(title.getFont().deriveFont(Font.BOLD, 22f));
        JButton saveButton = new JButton("Add Rate Period"); JButton reloadButton = new JButton("Reload");
        saveButton.addActionListener(event -> saveRate()); reloadButton.addActionListener(event -> reloadRates());
        JPanel form = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        form.add(new JLabel("From")); form.add(effectiveFromField); form.add(new JLabel("To")); form.add(effectiveToField);
        form.add(new JLabel("Hourly Rate")); form.add(hourlyRateField); form.add(new JLabel("Currency")); form.add(currencyField);
        form.add(new JLabel("Notes")); form.add(notesField); form.add(saveButton); form.add(reloadButton);
        JTable table = new JTable(tableModel); TableSupport.configureStandardTable(table); table.setAutoCreateRowSorter(true);
        JPanel header = new JPanel(new BorderLayout(8, 8)); header.add(title, BorderLayout.NORTH); header.add(form, BorderLayout.CENTER);
        add(header, BorderLayout.NORTH); add(new JScrollPane(table), BorderLayout.CENTER);
    }

    private void saveRate() {
        try {
            LocalDate effectiveFrom = LocalDate.parse(effectiveFromField.getText().trim());
            String endText = effectiveToField.getText().trim();
            LocalDate effectiveTo = endText.isBlank() ? null : LocalDate.parse(endText);
            BigDecimal hourlyRate = new BigDecimal(hourlyRateField.getText().trim());
            Currency currency = Currency.getInstance(currencyField.getText().trim().toUpperCase());
            saveRatePeriodUseCase.execute(new RatePeriod(UUID.randomUUID(), effectiveFrom, effectiveTo, hourlyRate, currency, notesField.getText()));
            reloadRates();
        } catch (Exception exception) {
            JOptionPane.showMessageDialog(this, exception.getMessage(), "Rate save error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void reloadRates() {
        tableModel.setRowCount(0);
        for (RatePeriod p : loadRatePeriodsUseCase.execute()) {
            tableModel.addRow(new Object[]{p.effectiveFrom(), p.effectiveTo() == null ? "open" : p.effectiveTo(), p.hourlyRate().toPlainString(), p.currency().getCurrencyCode(), p.notes(), p.id()});
        }
    }
}
