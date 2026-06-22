package com.workhour.ui.billing;

import com.workhour.application.usecase.LoadPayrollReportUseCase;
import com.workhour.application.usecase.LoadProfilesUseCase;
import com.workhour.application.usecase.LoadUserSettingsUseCase;
import com.workhour.domain.payroll.PayrollReport;
import com.workhour.domain.payroll.PayrollReportSummary;
import com.workhour.domain.profile.Profile;
import com.workhour.domain.settings.UserSettings;
import com.workhour.ui.export.ReportExportSupport;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.Currency;
import java.util.Objects;

public final class BillingDocumentPanel extends JPanel {
    private final LoadPayrollReportUseCase payrollUseCase;
    private final LoadUserSettingsUseCase settingsUseCase;
    private final LoadProfilesUseCase profilesUseCase;
    private final JComboBox<String> documentTypeBox = new JComboBox<>(new String[]{"Invoice to Employer", "Receipt from Employer"});
    private final JComboBox<String> periodBox = new JComboBox<>(new String[]{"This Week", "This Month", "Custom"});
    private final JTextField startDateField = new JTextField(10);
    private final JTextField endDateField = new JTextField(10);
    private final JTextField documentNumberField = new JTextField(22);
    private final JTextField employerNameField = new JTextField("Employer / Company Name", 28);
    private final JTextField employerEmailField = new JTextField(28);
    private final JTextArea employerAddressArea = new JTextArea(4, 28);
    private final JTextField paymentTermsField = new JTextField("Due on receipt", 28);
    private final JTextArea notesArea = new JTextArea(5, 38);

    public BillingDocumentPanel(LoadPayrollReportUseCase payrollUseCase, LoadUserSettingsUseCase settingsUseCase, LoadProfilesUseCase profilesUseCase) {
        super(new BorderLayout(12, 12));
        this.payrollUseCase = Objects.requireNonNull(payrollUseCase);
        this.settingsUseCase = Objects.requireNonNull(settingsUseCase);
        this.profilesUseCase = Objects.requireNonNull(profilesUseCase);
        buildLayout();
        setThisMonth();
        documentNumberField.setText(defaultDocumentNumber());
    }

    private void buildLayout() {
        setBorder(BorderFactory.createEmptyBorder(18, 18, 18, 18));
        JLabel title = new JLabel("Billing Documents");
        title.setFont(title.getFont().deriveFont(Font.BOLD, 22f));
        JLabel description = new JLabel("Generate professional weekly/monthly invoices to an employer or receipts from the employer point of view for paid hours.");
        JButton thisWeekButton = new JButton("This Week");
        JButton thisMonthButton = new JButton("This Month");
        JButton generateButton = new JButton("Generate Printable Document");
        thisWeekButton.addActionListener(event -> setThisWeek());
        thisMonthButton.addActionListener(event -> setThisMonth());
        generateButton.addActionListener(event -> generateDocument());
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        actions.add(thisWeekButton); actions.add(thisMonthButton); actions.add(generateButton);
        JPanel header = new JPanel(new BorderLayout(8, 8));
        JPanel text = new JPanel(new java.awt.GridLayout(0, 1, 0, 4)); text.add(title); text.add(description);
        header.add(text, BorderLayout.CENTER); header.add(actions, BorderLayout.EAST);
        add(header, BorderLayout.NORTH);
        add(form(), BorderLayout.CENTER);
    }

    private JPanel form() {
        JPanel form = new JPanel(new GridBagLayout());
        GridBagConstraints gbc = new GridBagConstraints(); gbc.insets = new Insets(5,5,5,5); gbc.fill = GridBagConstraints.HORIZONTAL;
        int row = 0;
        addRow(form, gbc, row++, "Document type", documentTypeBox);
        addRow(form, gbc, row++, "Period", periodBox);
        addRow(form, gbc, row++, "Start date", startDateField);
        addRow(form, gbc, row++, "End date", endDateField);
        addRow(form, gbc, row++, "Document number", documentNumberField);
        addRow(form, gbc, row++, "Employer name", employerNameField);
        addRow(form, gbc, row++, "Employer email", employerEmailField);
        addRow(form, gbc, row++, "Employer address", new javax.swing.JScrollPane(employerAddressArea));
        addRow(form, gbc, row++, "Payment terms", paymentTermsField);
        addRow(form, gbc, row, "Notes", new javax.swing.JScrollPane(notesArea));
        return form;
    }

    private void addRow(JPanel form, GridBagConstraints gbc, int row, String label, java.awt.Component component) {
        gbc.gridx = 0; gbc.gridy = row; gbc.weightx = 0; form.add(new JLabel(label), gbc);
        gbc.gridx = 1; gbc.gridy = row; gbc.weightx = 1; form.add(component, gbc);
    }

    private void setThisWeek() {
        LocalDate today = LocalDate.now();
        LocalDate start = today.minusDays(today.getDayOfWeek().getValue() - 1L);
        startDateField.setText(start.toString());
        endDateField.setText(start.plusDays(6).toString());
        periodBox.setSelectedItem("This Week");
    }

    private void setThisMonth() {
        YearMonth month = YearMonth.now();
        startDateField.setText(month.atDay(1).toString());
        endDateField.setText(month.atEndOfMonth().toString());
        periodBox.setSelectedItem("This Month");
    }

    private String defaultDocumentNumber() {
        return "WH-" + LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE) + "-001";
    }

    private void generateDocument() {
        try {
            UserSettings settings = settingsUseCase.execute();
            Profile active = profilesUseCase.execute().stream()
                    .filter(profile -> profile.id().equals(settings.currentProfileId()))
                    .findFirst()
                    .orElseThrow(() -> new IllegalStateException("Active profile was not found."));
            Currency displayCurrency = settings.displayCurrency();
            LocalDate start = LocalDate.parse(startDateField.getText().trim());
            LocalDate end = LocalDate.parse(endDateField.getText().trim());
            PayrollReport report = payrollUseCase.execute(start, end, displayCurrency);
            String html = documentHtml(active, report, settings);
            String prefix = String.valueOf(documentTypeBox.getSelectedItem()).startsWith("Receipt") ? "receipt" : "invoice";
            ReportExportSupport.saveHtmlReport(this, prefix.toUpperCase() + " " + documentNumberField.getText(), html,
                    "workhour-" + prefix + "-" + documentNumberField.getText().replaceAll("[^A-Za-z0-9_-]", "-") + ".html");
        } catch (Exception exception) {
            JOptionPane.showMessageDialog(this, exception.getMessage(), "Billing document error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private String documentHtml(Profile profile, PayrollReport report, UserSettings settings) {
        PayrollReportSummary s = report.summary();
        boolean receipt = String.valueOf(documentTypeBox.getSelectedItem()).startsWith("Receipt");
        String title = receipt ? "HOURS PAYMENT RECEIPT" : "PROFESSIONAL HOURS INVOICE";
        String amountLabel = receipt ? "Amount Paid" : "Amount Due";
        return """
                <style>
                body{font-family:Arial,sans-serif;padding:34px;color:#111827}.top{display:flex;justify-content:space-between;align-items:flex-start}.brand{font-size:30px;font-weight:700}.doc{font-size:24px;font-weight:700;color:#2563eb}.box{border:1px solid #d1d5db;border-radius:10px;padding:16px;margin-top:18px}.grid{display:grid;grid-template-columns:1fr 1fr;gap:18px}table{width:100%%;border-collapse:collapse;margin-top:18px}th,td{border:1px solid #d1d5db;padding:10px;text-align:left}th{background:#f3f4f6}.total{font-size:22px;font-weight:700;text-align:right;margin-top:18px}.muted{color:#6b7280}.signature{margin-top:52px;border-top:1px solid #111827;width:260px;padding-top:8px}
                </style>
                <div class='top'><div><div class='brand'>WorkHour</div><div class='muted'>Payroll-grade hours and income record</div></div><div class='doc'>%s</div></div>
                <div class='grid'>
                  <div class='box'><b>From / Employee</b><br>%s<br>%s<br>%s<br>%s</div>
                  <div class='box'><b>To / Employer</b><br>%s<br>%s<br>%s</div>
                </div>
                <div class='box'><b>Document No:</b> %s<br><b>Period:</b> %s to %s<br><b>Terms:</b> %s</div>
                <table><tr><th>Description</th><th>Hours Worked</th><th>Expected Hours</th><th>Over / Less</th><th>%s</th></tr>
                <tr><td>Professional hours for selected billing period</td><td>%s</td><td>%s</td><td>%s</td><td>%s</td></tr></table>
                <div class='total'>%s: %s</div>
                <div class='box'><b>Expected Pay:</b> %s<br><b>Extra Earned / Money Lost:</b> %s<br><b>Notes:</b><br>%s</div>
                <div class='signature'>Authorized signature</div>
                """.formatted(
                title,
                escape(profile.displayName()), escape(profile.employeeIdentityLine()), escape(profile.workEmail()), escape(profile.workPhone()),
                escape(employerNameField.getText()), escape(employerEmailField.getText()), escape(employerAddressArea.getText()).replace("\n", "<br>"),
                escape(documentNumberField.getText()), report.startDate(), report.endDate(), escape(paymentTermsField.getText()), amountLabel,
                s.totalHoursWorked().toDisplayText(), s.totalHoursExpected().toDisplayText(), escape(s.hoursVarianceLabel()), money(settings.displayCurrency(), s.convertedGrossTotal()),
                amountLabel, money(settings.displayCurrency(), s.convertedGrossTotal()), money(settings.displayCurrency(), s.expectedConvertedGrossTotal()), escape(s.payVarianceLabel()), escape(notesArea.getText()).replace("\n", "<br>")
        );
    }

    private String money(Currency currency, BigDecimal amount) { return currency.getCurrencyCode() + " " + amount.toPlainString(); }
    private String escape(String value) { return value == null ? "" : value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;"); }
}
