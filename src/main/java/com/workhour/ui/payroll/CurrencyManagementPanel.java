package com.workhour.ui.payroll;

import com.workhour.application.usecase.LoadCurrencyRatesUseCase;
import com.workhour.application.usecase.SaveCurrencyRateUseCase;
import com.workhour.domain.payroll.CurrencyConversionRate;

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

public final class CurrencyManagementPanel extends JPanel {
    private final LoadCurrencyRatesUseCase loadCurrencyRatesUseCase;
    private final SaveCurrencyRateUseCase saveCurrencyRateUseCase;
    private final JTextField fromCurrencyField = new JTextField("USD", 4);
    private final JTextField toCurrencyField = new JTextField("GBP", 4);
    private final JTextField rateField = new JTextField("0.73415", 8);
    private final JTextField effectiveFromField = new JTextField(LocalDate.now().withDayOfYear(1).toString(), 10);
    private final JTextField notesField = new JTextField("User-set conversion rate", 24);
    private final DefaultTableModel tableModel = new DefaultTableModel(new Object[]{"From", "To", "Rate", "Effective From", "Notes", "ID"}, 0) {
        @Override public boolean isCellEditable(int row, int column) { return false; }
    };

    public CurrencyManagementPanel(LoadCurrencyRatesUseCase loadCurrencyRatesUseCase, SaveCurrencyRateUseCase saveCurrencyRateUseCase) {
        this.loadCurrencyRatesUseCase = Objects.requireNonNull(loadCurrencyRatesUseCase, "loadCurrencyRatesUseCase cannot be null");
        this.saveCurrencyRateUseCase = Objects.requireNonNull(saveCurrencyRateUseCase, "saveCurrencyRateUseCase cannot be null");
        buildLayout(); reloadRates();
    }

    private void buildLayout() {
        setLayout(new BorderLayout(12, 12)); setBorder(BorderFactory.createEmptyBorder(18, 18, 18, 18));
        JLabel title = new JLabel("Currency Conversion Rates"); title.setFont(title.getFont().deriveFont(Font.BOLD, 22f));
        JButton saveButton = new JButton("Add Conversion Rate"); JButton reloadButton = new JButton("Reload");
        saveButton.addActionListener(event -> saveRate()); reloadButton.addActionListener(event -> reloadRates());
        JPanel form = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        form.add(new JLabel("From")); form.add(fromCurrencyField); form.add(new JLabel("To")); form.add(toCurrencyField);
        form.add(new JLabel("Rate")); form.add(rateField); form.add(new JLabel("Effective From")); form.add(effectiveFromField);
        form.add(new JLabel("Notes")); form.add(notesField); form.add(saveButton); form.add(reloadButton);
        JTable table = new JTable(tableModel); TableSupport.configureStandardTable(table); table.setAutoCreateRowSorter(true);
        JPanel header = new JPanel(new BorderLayout(8, 8)); header.add(title, BorderLayout.NORTH); header.add(form, BorderLayout.CENTER);
        add(header, BorderLayout.NORTH); add(new JScrollPane(table), BorderLayout.CENTER);
    }

    private void saveRate() {
        try {
            Currency from = Currency.getInstance(fromCurrencyField.getText().trim().toUpperCase());
            Currency to = Currency.getInstance(toCurrencyField.getText().trim().toUpperCase());
            BigDecimal rate = new BigDecimal(rateField.getText().trim());
            LocalDate effectiveFrom = LocalDate.parse(effectiveFromField.getText().trim());
            saveCurrencyRateUseCase.execute(new CurrencyConversionRate(UUID.randomUUID(), from, to, rate, effectiveFrom, notesField.getText()));
            reloadRates();
        } catch (Exception exception) {
            JOptionPane.showMessageDialog(this, exception.getMessage(), "Currency save error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void reloadRates() {
        tableModel.setRowCount(0);
        for (CurrencyConversionRate r : loadCurrencyRatesUseCase.execute()) {
            tableModel.addRow(new Object[]{r.fromCurrency().getCurrencyCode(), r.toCurrency().getCurrencyCode(), r.conversionRate().toPlainString(), r.effectiveFrom(), r.notes(), r.id()});
        }
    }
}
