package com.workhour.ui.billing;

import com.workhour.application.usecase.LoadPayrollReportUseCase;
import com.workhour.application.usecase.LoadProfilesUseCase;
import com.workhour.application.usecase.LoadUserSettingsUseCase;
import com.workhour.domain.payroll.PayrollDayCalculation;
import com.workhour.domain.payroll.PayrollReport;
import com.workhour.domain.payroll.PayrollReportSummary;
import com.workhour.domain.profile.Profile;
import com.workhour.domain.settings.UserSettings;
import com.workhour.domain.value.WorkDuration;

import javax.imageio.ImageIO;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JEditorPane;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.BorderLayout;
import java.awt.Desktop;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.temporal.WeekFields;
import java.util.ArrayList;
import java.util.Currency;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.prefs.Preferences;

public final class BillingDocumentPanel extends JPanel {
    private static final String TYPE_INVOICE = "Invoice to Employer";
    private static final String TYPE_RECEIPT = "Receipt from Employer";
    private static final String PERIOD_WEEK = "This Week";
    private static final String PERIOD_MONTH = "This Month";
    private static final String PERIOD_CUSTOM = "Custom";
    private static final String FORMAT_HTML = "HTML";
    private static final String FORMAT_PNG = "PNG";
    private static final String DEFAULT_PAYMENT_TERMS = "Active hours logged in manic time";
    private static final DateTimeFormatter DOC_DATE_FORMAT = DateTimeFormatter.ofPattern("yyMMdd");
    private static final DateTimeFormatter PRINTED_AT_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final LoadPayrollReportUseCase payrollUseCase;
    private final LoadUserSettingsUseCase settingsUseCase;
    private final LoadProfilesUseCase profilesUseCase;
    private final Preferences preferences = Preferences.userNodeForPackage(BillingDocumentPanel.class);

    private final JComboBox<String> documentTypeBox = new JComboBox<>(new String[]{TYPE_INVOICE, TYPE_RECEIPT});
    private final JComboBox<String> periodBox = new JComboBox<>(new String[]{PERIOD_WEEK, PERIOD_MONTH, PERIOD_CUSTOM});
    private final JComboBox<String> outputFormatBox = new JComboBox<>(new String[]{FORMAT_HTML, FORMAT_PNG});
    private final JTextField startDateField = new JTextField(10);
    private final JTextField endDateField = new JTextField(10);
    private final JTextField documentNumberField = new JTextField(22);

    private final JCheckBox miniInvoiceCheck = unchecked("Mini invoice / compact proof layout");
    private final JCheckBox printRateColumnCheck = checked("Rate column");
    private final JCheckBox printLineTotalColumnCheck = checked("Line total column");
    private final JCheckBox printAccumulatedTotalColumnCheck = checked("Accumulated total column");

    private final JCheckBox fromNameCheck = checked("Name");
    private final JCheckBox fromRoleCodeCheck = checked("Role / Employee Code");
    private final JCheckBox fromWorkEmailCheck = checked("Work Email");
    private final JCheckBox fromPersonalEmailCheck = unchecked("Personal Email");
    private final JCheckBox fromWorkPhoneCheck = checked("Work Contact");
    private final JCheckBox fromPersonalPhoneCheck = unchecked("Personal Contact");
    private final JCheckBox fromLinkedInCheck = unchecked("LinkedIn / Social Link");
    private final JCheckBox fromTempAddressCheck = unchecked("Temporary Address");
    private final JCheckBox fromPermanentAddressCheck = unchecked("Permanent Address");

    private final JCheckBox toNameCheck = checked("Name");
    private final JCheckBox toEmailCheck = checked("Email");
    private final JCheckBox toAddressCheck = checked("Address");

    private final JTextField employerNameField = new JTextField(28);
    private final JTextField employerEmailField = new JTextField(28);
    private final JTextArea employerAddressArea = new JTextArea(3, 28);

    private final JCheckBox printTermsCheck = checked("Print payment terms");
    private final JTextField paymentTermsField = new JTextField(DEFAULT_PAYMENT_TERMS, 32);
    private final JCheckBox printNotesCheck = unchecked("Print notes");
    private final JTextArea notesArea = new JTextArea(4, 38);
    private final JCheckBox printSignatureCheck = unchecked("Print signature line");

    private final JCheckBox printBankSectionCheck = unchecked("Print receiving bank details");
    private final JCheckBox bankNameCheck = checked("Bank Name");
    private final JCheckBox bankAccountNameCheck = checked("Account Name");
    private final JCheckBox bankAccountNumberCheck = checked("Account Number");
    private final JCheckBox bankIbanCheck = unchecked("IBAN");
    private final JCheckBox bankSwiftCheck = unchecked("SWIFT / BIC");
    private final JCheckBox bankAddressCheck = unchecked("Bank Address");
    private final JTextField bankNameField = new JTextField(28);
    private final JTextField bankAccountNameField = new JTextField(28);
    private final JTextField bankAccountNumberField = new JTextField(28);
    private final JTextField bankIbanField = new JTextField(28);
    private final JTextField bankSwiftField = new JTextField(28);
    private final JTextArea bankAddressArea = new JTextArea(3, 28);

    private boolean loadingCachedState;

    public BillingDocumentPanel(LoadPayrollReportUseCase payrollUseCase, LoadUserSettingsUseCase settingsUseCase, LoadProfilesUseCase profilesUseCase) {
        super(new BorderLayout(12, 12));
        this.payrollUseCase = Objects.requireNonNull(payrollUseCase);
        this.settingsUseCase = Objects.requireNonNull(settingsUseCase);
        this.profilesUseCase = Objects.requireNonNull(profilesUseCase);
        buildLayout();
        loadCachedState();
        installListeners();
        ensureDatesAndDocumentNumber();
    }

    private void buildLayout() {
        setBorder(BorderFactory.createEmptyBorder(18, 18, 18, 18));

        JLabel title = new JLabel("Billing Documents");
        title.setFont(title.getFont().deriveFont(Font.BOLD, 22f));
        JLabel description = new JLabel("Generate professional hours invoices, receipts, HTML reports, or PNG proof documents.");

        JButton previousButton = new JButton("Previous");
        JButton nextButton = new JButton("Next");
        JButton thisWeekButton = new JButton("This Week");
        JButton thisMonthButton = new JButton("This Month");
        JButton generateButton = new JButton("Generate Document");

        previousButton.addActionListener(event -> shiftPeriod(-1));
        nextButton.addActionListener(event -> shiftPeriod(1));
        thisWeekButton.addActionListener(event -> setThisWeek());
        thisMonthButton.addActionListener(event -> setThisMonth());
        generateButton.addActionListener(event -> generateDocument());

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        actions.add(previousButton);
        actions.add(nextButton);
        actions.add(thisWeekButton);
        actions.add(thisMonthButton);
        actions.add(generateButton);

        JPanel header = new JPanel(new BorderLayout(8, 8));
        JPanel text = new JPanel(new java.awt.GridLayout(0, 1, 0, 4));
        text.add(title);
        text.add(description);
        header.add(text, BorderLayout.CENTER);
        header.add(actions, BorderLayout.EAST);
        add(header, BorderLayout.NORTH);
        add(new JScrollPane(form()), BorderLayout.CENTER);
    }

    private JPanel form() {
        JPanel form = new JPanel(new GridBagLayout());
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(5, 5, 5, 5);
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.anchor = GridBagConstraints.WEST;
        int row = 0;

        row = sectionTitle(form, gbc, row, "Document");
        addRow(form, gbc, row++, "Document type", documentTypeBox);
        addRow(form, gbc, row++, "Period", periodBox);
        addRow(form, gbc, row++, "Start date", startDateField);
        addRow(form, gbc, row++, "End date", endDateField);
        addRow(form, gbc, row++, "Document number", documentNumberField);
        addRow(form, gbc, row++, "Output format", outputFormatBox);
        addRow(form, gbc, row++, "Layout / Columns", checkPanel(miniInvoiceCheck, printRateColumnCheck, printLineTotalColumnCheck, printAccumulatedTotalColumnCheck));

        row = sectionTitle(form, gbc, row, "From details to print");
        addRow(form, gbc, row++, "From fields", checkPanel(fromNameCheck, fromRoleCodeCheck, fromWorkEmailCheck, fromPersonalEmailCheck, fromWorkPhoneCheck, fromPersonalPhoneCheck, fromLinkedInCheck, fromTempAddressCheck, fromPermanentAddressCheck));

        row = sectionTitle(form, gbc, row, "To / Employer details");
        addRow(form, gbc, row++, "Employer name", employerNameField);
        addRow(form, gbc, row++, "Employer email", employerEmailField);
        addRow(form, gbc, row++, "Employer address", new JScrollPane(employerAddressArea));
        addRow(form, gbc, row++, "To fields", checkPanel(toNameCheck, toEmailCheck, toAddressCheck));

        row = sectionTitle(form, gbc, row, "Payment / Receiving Bank Details");
        addRow(form, gbc, row++, "Bank section", printBankSectionCheck);
        addRow(form, gbc, row++, "Bank name", bankNameField);
        addRow(form, gbc, row++, "Account name", bankAccountNameField);
        addRow(form, gbc, row++, "Account number", bankAccountNumberField);
        addRow(form, gbc, row++, "IBAN", bankIbanField);
        addRow(form, gbc, row++, "SWIFT / BIC", bankSwiftField);
        addRow(form, gbc, row++, "Bank address", new JScrollPane(bankAddressArea));
        addRow(form, gbc, row++, "Bank fields", checkPanel(bankNameCheck, bankAccountNameCheck, bankAccountNumberCheck, bankIbanCheck, bankSwiftCheck, bankAddressCheck));

        row = sectionTitle(form, gbc, row, "Footer / Extra Details");
        addRow(form, gbc, row++, "Payment terms", paymentTermsField);
        addRow(form, gbc, row++, "Print terms", printTermsCheck);
        addRow(form, gbc, row++, "Notes", new JScrollPane(notesArea));
        addRow(form, gbc, row++, "Print notes", printNotesCheck);
        addRow(form, gbc, row, "Signature", printSignatureCheck);
        return form;
    }

    private int sectionTitle(JPanel form, GridBagConstraints gbc, int row, String title) {
        JLabel label = new JLabel(title);
        label.setFont(label.getFont().deriveFont(Font.BOLD, 15f));
        gbc.gridx = 0;
        gbc.gridy = row;
        gbc.gridwidth = 2;
        gbc.weightx = 1;
        gbc.insets = new Insets(row == 0 ? 0 : 14, 5, 3, 5);
        form.add(label, gbc);
        gbc.gridwidth = 1;
        gbc.insets = new Insets(5, 5, 5, 5);
        return row + 1;
    }

    private JPanel checkPanel(JCheckBox... checks) {
        JPanel panel = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        for (JCheckBox check : checks) {
            panel.add(check);
        }
        return panel;
    }

    private void addRow(JPanel form, GridBagConstraints gbc, int row, String label, java.awt.Component component) {
        gbc.gridx = 0;
        gbc.gridy = row;
        gbc.weightx = 0;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        form.add(new JLabel(label), gbc);

        gbc.gridx = 1;
        gbc.gridy = row;
        gbc.weightx = 1;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        form.add(component, gbc);
    }

    private void installListeners() {
        periodBox.addActionListener(event -> {
            if (!loadingCachedState) {
                updateDatesFromPeriodSelection();
                cacheState();
            }
        });
        documentTypeBox.addActionListener(event -> {
            if (!loadingCachedState) {
                refreshGeneratedDocumentNumberIfSafe();
                cacheState();
            }
        });
        outputFormatBox.addActionListener(event -> {
            if (!loadingCachedState) {
                cacheState();
            }
        });
        miniInvoiceCheck.addActionListener(event -> cacheState());
        printRateColumnCheck.addActionListener(event -> cacheState());
        printLineTotalColumnCheck.addActionListener(event -> cacheState());
        printAccumulatedTotalColumnCheck.addActionListener(event -> cacheState());
    }

    private void ensureDatesAndDocumentNumber() {
        if (startDateField.getText().isBlank() || endDateField.getText().isBlank()) {
            updateDatesFromPeriodSelection();
        }
        if (documentNumberField.getText().isBlank()) {
            documentNumberField.setText(nextDocumentNumber(documentPrefix()));
        }
    }

    private void updateDatesFromPeriodSelection() {
        Object selected = periodBox.getSelectedItem();
        if (PERIOD_WEEK.equals(selected)) {
            setThisWeek();
        } else if (PERIOD_MONTH.equals(selected)) {
            setThisMonth();
        }
    }

    private void setThisWeek() {
        LocalDate today = LocalDate.now();
        DayOfWeek startDay = loadWeekStartDay();
        int diff = Math.floorMod(today.getDayOfWeek().getValue() - startDay.getValue(), 7);
        LocalDate start = today.minusDays(diff);
        startDateField.setText(start.toString());
        endDateField.setText(start.plusDays(6).toString());
        periodBox.setSelectedItem(PERIOD_WEEK);
        cacheState();
    }

    private void setThisMonth() {
        YearMonth month = YearMonth.now();
        startDateField.setText(month.atDay(1).toString());
        endDateField.setText(month.atEndOfMonth().toString());
        periodBox.setSelectedItem(PERIOD_MONTH);
        cacheState();
    }

    private void shiftPeriod(int direction) {
        try {
            LocalDate start = LocalDate.parse(startDateField.getText().trim());
            LocalDate end = LocalDate.parse(endDateField.getText().trim());
            String period = String.valueOf(periodBox.getSelectedItem());
            if (PERIOD_WEEK.equals(period)) {
                start = start.plusWeeks(direction);
                end = start.plusDays(6);
            } else if (PERIOD_MONTH.equals(period)) {
                YearMonth shifted = YearMonth.from(start).plusMonths(direction);
                start = shifted.atDay(1);
                end = shifted.atEndOfMonth();
            } else {
                long days = java.time.temporal.ChronoUnit.DAYS.between(start, end) + 1;
                start = start.plusDays(days * direction);
                end = end.plusDays(days * direction);
            }
            startDateField.setText(start.toString());
            endDateField.setText(end.toString());
            cacheState();
        } catch (Exception exception) {
            JOptionPane.showMessageDialog(this, "Set a valid start and end date before using Previous / Next.", "Invalid period", JOptionPane.WARNING_MESSAGE);
        }
    }

    private DayOfWeek loadWeekStartDay() {
        try {
            return settingsUseCase.execute().weekStartDay();
        } catch (Exception ignored) {
            return DayOfWeek.MONDAY;
        }
    }

    private void generateDocument() {
        try {
            cacheState();
            UserSettings settings = settingsUseCase.execute();
            Profile active = profilesUseCase.execute().stream()
                    .filter(profile -> profile.id().equals(settings.currentProfileId()))
                    .findFirst()
                    .orElseThrow(() -> new IllegalStateException("Active profile was not found."));
            Currency displayCurrency = settings.displayCurrency();
            LocalDate start = LocalDate.parse(startDateField.getText().trim());
            LocalDate end = LocalDate.parse(endDateField.getText().trim());
            PayrollReport report = payrollUseCase.execute(start, end, displayCurrency);
            String completeHtml = completeDocumentHtml(active, report, settings);
            String prefix = String.valueOf(documentTypeBox.getSelectedItem()).startsWith("Receipt") ? "receipt" : "invoice";
            String documentNo = safeFilePart(documentNumberField.getText());
            String title = documentTitle();
            String format = String.valueOf(outputFormatBox.getSelectedItem());
            Path saved = FORMAT_PNG.equals(format)
                    ? savePngDocument(title, completeHtml, "workhour-" + prefix + "-" + documentNo + ".png")
                    : saveHtmlDocument(title, completeHtml, "workhour-" + prefix + "-" + documentNo + ".html");
            if (saved != null) {
                rememberGeneratedDocumentNumber();
                documentNumberField.setText(nextDocumentNumber(documentPrefix()));
                cacheState();
                askOpenReportOrDirectory(saved);
            }
        } catch (Exception exception) {
            JOptionPane.showMessageDialog(this, exception.getMessage(), "Billing document error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private String completeDocumentHtml(Profile profile, PayrollReport report, UserSettings settings) {
        String body = documentBodyHtml(profile, report, settings);
        return """
                <!doctype html>
                <html>
                <head>
                  <meta charset='UTF-8'>
                  <title>%s</title>
                  <style>
                    body{font-family:Arial,sans-serif;padding:34px;color:#111827;background:#ffffff;font-size:13px;}
                    .doc-title{font-size:28px;font-weight:800;color:#1d4ed8;letter-spacing:.6px;margin-bottom:12px;}
                    .section{border:1px solid #d1d5db;border-radius:10px;padding:14px;margin-top:14px;box-sizing:border-box;}
                    .section-title{font-weight:700;margin-bottom:8px;color:#111827;}
                    .two-col{width:100%%;border-spacing:14px 0;margin-top:10px;table-layout:fixed;}
                    .two-col td{vertical-align:stretch;width:50%%;}
                    .party-card{min-height:145px;height:100%%;}
                    .line{margin:2px 0;}
                    .meta{color:#374151;margin-top:2px;}
                    table.items{width:100%%;border-collapse:collapse;margin-top:18px;}
                    table.items th,table.items td{border:1px solid #d1d5db;padding:8px;text-align:left;vertical-align:top;}
                    table.items th{background:#f3f4f6;}
                    table.summary-table{width:100%%;border-collapse:collapse;margin-top:10px;}
                    table.summary-table th,table.summary-table td{border:1px solid #d1d5db;padding:9px;text-align:left;vertical-align:top;}
                    table.summary-table th{background:#f3f4f6;}
                    .amount{text-align:right;white-space:nowrap;}
                    .total-row td{font-weight:700;background:#f9fafb;}
                    .muted{color:#6b7280;}
                    .validation{font-size:12px;color:#374151;line-height:1.6;}
                    .signature{margin-top:48px;border-top:1px solid #111827;width:270px;padding-top:8px;}
                    .printed{margin-top:26px;text-align:right;color:#6b7280;font-size:12px;}
                  </style>
                </head>
                <body>%s</body>
                </html>
                """.formatted(escape(documentTitle()), body);
    }

    private String documentBodyHtml(Profile profile, PayrollReport report, UserSettings settings) {
        PayrollReportSummary s = report.summary();
        boolean receipt = isReceipt();
        StringBuilder html = new StringBuilder();
        html.append("<div class='doc-title'>").append(escape(documentTitle())).append("</div>");

        if (!miniInvoiceCheck.isSelected()) {
            html.append("<table class='two-col'><tr>");
            html.append("<td>").append(partySectionHtml(receipt ? "From / Employer" : "From / Employee", receipt ? toLines() : fromLines(profile))).append("</td>");
            html.append("<td>").append(partySectionHtml(receipt ? "To / Employee" : "To / Employer", receipt ? fromLines(profile) : toLines())).append("</td>");
            html.append("</tr></table>");
        }

        List<String> documentLines = new ArrayList<>();
        addLine(documentLines, "Document No", documentNumberField.getText());
        addLine(documentLines, "Period", report.startDate() + " to " + report.endDate());
        addLine(documentLines, "Period Detail", periodDetailText(report));
        if (printTermsCheck.isSelected() && !paymentTermsField.getText().isBlank()) {
            addLine(documentLines, "Terms", paymentTermsField.getText());
        }
        html.append(sectionHtml(miniInvoiceCheck.isSelected() ? "Details" : "Document Details", documentLines));

        html.append(itemsTable(report, settings));

        html.append(paymentSummaryTable(report, settings));

        String conversion = conversionSectionHtml(report, settings);
        if (!conversion.isBlank()) {
            html.append(conversion);
        }

        if (!miniInvoiceCheck.isSelected()) {
            String bank = bankSectionHtml();
            if (!bank.isBlank()) {
                html.append(bank);
            }
        }

        if (!miniInvoiceCheck.isSelected() && printNotesCheck.isSelected() && !notesArea.getText().isBlank()) {
            html.append(sectionHtml("Notes", List.of(notesArea.getText())));
        }

        if (!miniInvoiceCheck.isSelected()) {
            html.append("<div class='section validation'><div class='section-title'>Validation</div>");
            html.append("This computerized document was generated by WorkHour from approved time records for the selected billing period. ");
            html.append("It includes ").append(report.dayCalculations().size()).append(" calculated day row(s).");
            if (!report.issues().isEmpty()) {
                html.append("<br><b>Calculation warnings:</b> ").append(escape(String.join("; ", report.issues())));
            }
            html.append("</div>");
        }

        if (!miniInvoiceCheck.isSelected() && printSignatureCheck.isSelected()) {
            html.append("<div class='signature'>Authorized Signature</div>");
        }

        html.append("<div class='printed'>Printed at: ").append(LocalDateTime.now().format(PRINTED_AT_FORMAT)).append("</div>");
        return html.toString();
    }

    private String itemsTable(PayrollReport report, UserSettings settings) {
        RoundingMode rounding = rounding(settings);
        Currency currency = settings.displayCurrency();
        StringBuilder html = new StringBuilder();
        boolean showRate = printRateColumnCheck.isSelected();
        boolean showLineTotal = printLineTotalColumnCheck.isSelected();
        boolean showAccumulated = printAccumulatedTotalColumnCheck.isSelected();
        int visibleColumns = 4 + (showRate ? 1 : 0) + (showLineTotal ? 1 : 0) + (showAccumulated ? 1 : 0);

        html.append("<table class='items'>");
        html.append("<tr><th>Date</th><th>Day</th><th>Type</th><th>Total Hours Worked</th>");
        if (showRate) {
            html.append("<th>Rate</th>");
        }
        if (showLineTotal) {
            html.append("<th>Line Total</th>");
        }
        if (showAccumulated) {
            html.append("<th>Accumulated Total</th>");
        }
        html.append("</tr>");

        BigDecimal accumulated = BigDecimal.ZERO.setScale(settings.moneyScale(), rounding);
        int accumulatedMinutes = 0;
        for (PayrollDayCalculation day : report.dayCalculations()) {
            accumulated = accumulated.add(day.convertedAmount()).setScale(settings.moneyScale(), rounding);
            accumulatedMinutes += day.duration().totalMinutes();
            html.append("<tr>")
                    .append("<td>").append(day.workDate()).append("</td>")
                    .append("<td>").append(escape(day.workDate().getDayOfWeek().toString())).append("</td>")
                    .append("<td>").append(escape(day.payCategory().toString())).append("</td>")
                    .append("<td>").append(day.duration().toDisplayText()).append("</td>");
            if (showRate) {
                html.append("<td>").append(escape(rateText(day, settings))).append("</td>");
            }
            if (showLineTotal) {
                html.append("<td class='amount'>")
                        .append(day.duration().toDisplayText()).append("<br>")
                        .append(escape(sourceAndConvertedAmountText(day, settings)))
                        .append("</td>");
            }
            if (showAccumulated) {
                html.append("<td class='amount'>")
                        .append(WorkDuration.ofMinutes(accumulatedMinutes).toDisplayText()).append("<br>")
                        .append(money(currency, accumulated, settings.moneyScale(), rounding))
                        .append("</td>");
            }
            html.append("</tr>");
        }
        PayrollReportSummary s = report.summary();
        html.append("<tr class='total-row'>")
                .append("<td colspan='").append(Math.max(1, visibleColumns - (showLineTotal ? 1 : 0) - (showAccumulated ? 1 : 0))).append("'>Total</td>");
        if (showLineTotal) {
            html.append("<td class='amount'>")
                    .append(s.totalHoursWorked().toDisplayText()).append("<br>")
                    .append(money(currency, s.convertedGrossTotal(), settings.moneyScale(), rounding))
                    .append("</td>");
        }
        if (showAccumulated) {
            html.append("<td class='amount'>")
                    .append(s.totalHoursWorked().toDisplayText()).append("<br>")
                    .append(money(currency, s.convertedGrossTotal(), settings.moneyScale(), rounding))
                    .append("</td>");
        }
        html.append("</tr>");
        html.append("</table>");
        return html.toString();
    }

    private String paymentSummaryTable(PayrollReport report, UserSettings settings) {
        PayrollReportSummary s = report.summary();
        RoundingMode rounding = rounding(settings);
        Currency currency = settings.displayCurrency();
        return """
                <div class='section'>
                  <div class='section-title'>Payment Summary</div>
                  <table class='summary-table'>
                    <tr><th>Calculated Total Pay</th><th>Expected Pay</th><th>Over / Less</th></tr>
                    <tr><td>%s</td><td>%s</td><td>%s</td></tr>
                    <tr><th>Total Hours Worked</th><th>Total Hours Expected</th><th>Hours Over / Less</th></tr>
                    <tr><td>%s</td><td>%s</td><td>%s</td></tr>
                  </table>
                </div>
                """.formatted(
                money(currency, s.convertedGrossTotal(), settings.moneyScale(), rounding),
                money(currency, s.expectedConvertedGrossTotal(), settings.moneyScale(), rounding),
                escape(payVarianceText(currency, s.convertedPayVariance(), settings)),
                s.totalHoursWorked().toDisplayText(),
                s.totalHoursExpected().toDisplayText(),
                escape(s.hoursVarianceLabel())
        );
    }

    private String conversionSectionHtml(PayrollReport report, UserSettings settings) {
        PayrollDayCalculation first = report.dayCalculations().stream().findFirst().orElse(null);
        if (first == null) {
            return "";
        }
        List<String> lines = new ArrayList<>();
        addLine(lines, "Source Currency", first.sourceCurrency().getCurrencyCode());
        addLine(lines, "Display Currency", settings.displayCurrency().getCurrencyCode());
        addLine(lines, "Conversion Rate", first.conversionRate() == null ? "1" : first.conversionRate().toPlainString());
        addLine(lines, "Source Total", money(first.sourceCurrency(), report.summary().sourceGrossTotal(), settings.moneyScale(), rounding(settings)));
        addLine(lines, "Converted Total", money(settings.displayCurrency(), report.summary().convertedGrossTotal(), settings.moneyScale(), rounding(settings)));
        if (!first.sourceCurrency().equals(settings.displayCurrency()) && first.hourlyRate() != null && first.conversionRate() != null) {
            BigDecimal convertedRate = first.hourlyRate().multiply(first.conversionRate());
            addLine(lines, "Example Converted Hourly Rate", first.sourceCurrency().getCurrencyCode() + " "
                    + first.hourlyRate().setScale(settings.rateScale(), rounding(settings)).toPlainString()
                    + " → " + settings.displayCurrency().getCurrencyCode() + " "
                    + convertedRate.setScale(settings.rateScale(), rounding(settings)).toPlainString());
        }
        return sectionHtml("Currency / Conversion", lines);
    }

    private List<String> fromLines(Profile profile) {
        List<String> lines = new ArrayList<>();
        if (fromNameCheck.isSelected()) {
            addPlain(lines, profile.displayName());
        }
        if (fromRoleCodeCheck.isSelected()) {
            addPlain(lines, profile.employeeIdentityLine());
        }
        if (fromWorkEmailCheck.isSelected()) {
            addLine(lines, "Work Email", profile.workEmail());
        }
        if (fromPersonalEmailCheck.isSelected()) {
            addLine(lines, "Personal Email", profile.personalEmail());
        }
        if (fromWorkPhoneCheck.isSelected()) {
            addLine(lines, "Work Contact", profile.workPhone());
        }
        if (fromPersonalPhoneCheck.isSelected()) {
            addLine(lines, "Personal Contact", profile.personalPhone());
        }
        if (fromLinkedInCheck.isSelected()) {
            addLine(lines, "LinkedIn", profile.linkedInUrl());
        }
        if (fromTempAddressCheck.isSelected()) {
            addLine(lines, "Temporary Address", profile.temporaryAddress());
        }
        if (fromPermanentAddressCheck.isSelected()) {
            addLine(lines, "Permanent Address", profile.permanentAddress());
        }
        return lines;
    }

    private List<String> toLines() {
        List<String> lines = new ArrayList<>();
        if (toNameCheck.isSelected()) {
            addPlain(lines, employerNameField.getText());
        }
        if (toEmailCheck.isSelected()) {
            addLine(lines, "Email", employerEmailField.getText());
        }
        if (toAddressCheck.isSelected()) {
            addLine(lines, "Address", employerAddressArea.getText());
        }
        return lines;
    }

    private String bankSectionHtml() {
        if (!printBankSectionCheck.isSelected()) {
            return "";
        }
        List<String> lines = new ArrayList<>();
        if (bankNameCheck.isSelected()) {
            addLine(lines, "Bank Name", bankNameField.getText());
        }
        if (bankAccountNameCheck.isSelected()) {
            addLine(lines, "Account Name", bankAccountNameField.getText());
        }
        if (bankAccountNumberCheck.isSelected()) {
            addLine(lines, "Account Number", bankAccountNumberField.getText());
        }
        if (bankIbanCheck.isSelected()) {
            addLine(lines, "IBAN", bankIbanField.getText());
        }
        if (bankSwiftCheck.isSelected()) {
            addLine(lines, "SWIFT / BIC", bankSwiftField.getText());
        }
        if (bankAddressCheck.isSelected()) {
            addLine(lines, "Bank Address", bankAddressArea.getText());
        }
        return lines.isEmpty() ? "" : sectionHtml("Receiving Bank Details", lines);
    }

    private String partySectionHtml(String title, List<String> lines) {
        return sectionHtml(title, lines, " party-card");
    }

    private String sectionHtml(String title, List<String> lines) {
        return sectionHtml(title, lines, "");
    }

    private String sectionHtml(String title, List<String> lines, String extraClass) {
        StringBuilder html = new StringBuilder("<div class='section" + extraClass + "'>");
        html.append("<div class='section-title'>").append(escape(title)).append("</div>");
        for (String line : lines) {
            if (line != null && !line.isBlank()) {
                html.append("<div class='line'>").append(escape(line).replace("\n", "<br>")).append("</div>");
            }
        }
        html.append("</div>");
        return html.toString();
    }


    private String periodDetailText(PayrollReport report) {
        LocalDate start = report.startDate();
        LocalDate end = report.endDate();
        String period = String.valueOf(periodBox.getSelectedItem());
        WeekFields iso = WeekFields.ISO;
        if (PERIOD_WEEK.equals(period) || java.time.temporal.ChronoUnit.DAYS.between(start, end) <= 6) {
            int week = start.get(iso.weekOfWeekBasedYear());
            int weekYear = start.get(iso.weekBasedYear());
            return "Week " + week + ", " + weekYear + " • "
                    + start.getMonth().getDisplayName(java.time.format.TextStyle.FULL, Locale.ENGLISH) + " " + start.getYear();
        }
        if (PERIOD_MONTH.equals(period) || YearMonth.from(start).equals(YearMonth.from(end))) {
            return start.getMonth().getDisplayName(java.time.format.TextStyle.FULL, Locale.ENGLISH) + " " + start.getYear();
        }
        return start.getMonth().getDisplayName(java.time.format.TextStyle.SHORT, Locale.ENGLISH) + " " + start.getYear()
                + " to " + end.getMonth().getDisplayName(java.time.format.TextStyle.SHORT, Locale.ENGLISH) + " " + end.getYear();
    }

    private String sourceAndConvertedAmountText(PayrollDayCalculation day, UserSettings settings) {
        RoundingMode rounding = rounding(settings);
        String converted = money(settings.displayCurrency(), day.convertedAmount(), settings.moneyScale(), rounding);
        if (day.sourceCurrency().equals(settings.displayCurrency())) {
            return converted;
        }
        return money(day.sourceCurrency(), day.sourceAmount(), settings.moneyScale(), rounding) + " → " + converted;
    }

    private Path saveHtmlDocument(String title, String completeHtml, String suggestedFileName) throws IOException {
        JFileChooser chooser = chooser("Save HTML Billing Document", "HTML documents", "html", suggestedFileName);
        if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) {
            return null;
        }
        Path target = ensureExtension(chooser.getSelectedFile().toPath(), ".html");
        Files.createDirectories(target.toAbsolutePath().normalize().getParent());
        Files.writeString(target, completeHtml, StandardCharsets.UTF_8);
        return target;
    }

    private Path savePngDocument(String title, String completeHtml, String suggestedFileName) throws IOException {
        JFileChooser chooser = chooser("Save PNG Billing Document", "PNG images", "png", suggestedFileName);
        if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) {
            return null;
        }
        Path target = ensureExtension(chooser.getSelectedFile().toPath(), ".png");
        Files.createDirectories(target.toAbsolutePath().normalize().getParent());
        BufferedImage image = renderHtmlToImage(completeHtml);
        ImageIO.write(image, "png", target.toFile());
        return target;
    }

    private JFileChooser chooser(String title, String description, String extension, String suggestedFileName) {
        JFileChooser chooser = new JFileChooser(preferences.get("output.dir", System.getProperty("user.home", ".")));
        chooser.setDialogTitle(title);
        chooser.setFileFilter(new FileNameExtensionFilter(description, extension));
        chooser.setSelectedFile(Path.of(suggestedFileName).toFile());
        return chooser;
    }

    private BufferedImage renderHtmlToImage(String completeHtml) {
        JEditorPane pane = new JEditorPane("text/html", completeHtml);
        pane.setEditable(false);
        pane.setSize(new Dimension(980, 10));
        Dimension preferred = pane.getPreferredSize();
        int width = Math.max(980, preferred.width);
        int height = Math.max(1200, preferred.height + 40);
        pane.setSize(new Dimension(width, height));
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = image.createGraphics();
        graphics.setColor(java.awt.Color.WHITE);
        graphics.fillRect(0, 0, width, height);
        pane.printAll(graphics);
        graphics.dispose();
        return image;
    }

    private void askOpenReportOrDirectory(Path saved) {
        preferences.put("output.dir", saved.toAbsolutePath().normalize().getParent().toString());
        Object[] options = {"Open Report", "Open Directory", "Close"};
        int choice = JOptionPane.showOptionDialog(
                this,
                "Billing document generated successfully:\n" + saved,
                "Document Generated",
                JOptionPane.YES_NO_CANCEL_OPTION,
                JOptionPane.INFORMATION_MESSAGE,
                null,
                options,
                options[0]
        );
        if (choice == 0) {
            openPath(saved);
        } else if (choice == 1) {
            openPath(saved.toAbsolutePath().normalize().getParent());
        }
    }

    private void openPath(Path path) {
        if (!Desktop.isDesktopSupported()) {
            JOptionPane.showMessageDialog(this, "Opening files is not supported on this system.");
            return;
        }
        try {
            Desktop.getDesktop().open(path.toFile());
        } catch (IOException exception) {
            JOptionPane.showMessageDialog(this, "Could not open: " + exception.getMessage(), "Open error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void refreshGeneratedDocumentNumberIfSafe() {
        String current = documentNumberField.getText().trim();
        if (current.isBlank() || current.matches("^(IN|RC)-\\d{6}-\\d+$") || current.startsWith("WH-")) {
            documentNumberField.setText(nextDocumentNumber(documentPrefix()));
        }
    }

    private String nextDocumentNumber(String prefix) {
        String date = LocalDate.now().format(DOC_DATE_FORMAT);
        int next = preferences.getInt("doc.seq." + prefix + "." + date, 0) + 1;
        return prefix + "-" + date + "-" + next;
    }

    private void rememberGeneratedDocumentNumber() {
        String text = documentNumberField.getText().trim();
        java.util.regex.Matcher matcher = java.util.regex.Pattern.compile("^(IN|RC)-(\\d{6})-(\\d+)$").matcher(text);
        if (matcher.matches()) {
            String prefix = matcher.group(1);
            String date = matcher.group(2);
            int seq = Integer.parseInt(matcher.group(3));
            String key = "doc.seq." + prefix + "." + date;
            preferences.putInt(key, Math.max(preferences.getInt(key, 0), seq));
        }
    }

    private String documentPrefix() {
        return isReceipt() ? "RC" : "IN";
    }

    private boolean isReceipt() {
        return String.valueOf(documentTypeBox.getSelectedItem()).startsWith("Receipt");
    }

    private String documentTitle() {
        return isReceipt() ? "HOURS RECEIPT" : "HOURS INVOICE";
    }

    private String rateText(PayrollDayCalculation day, UserSettings settings) {
        RoundingMode rounding = rounding(settings);
        BigDecimal rate = day.hourlyRate() == null ? BigDecimal.ZERO : day.hourlyRate();
        BigDecimal multiplier = day.multiplier() == null ? BigDecimal.ONE : day.multiplier();
        String rateText = day.sourceCurrency().getCurrencyCode() + " " + rate.setScale(settings.rateScale(), rounding).toPlainString();
        if (multiplier.compareTo(BigDecimal.ONE) != 0) {
            rateText += " x " + multiplier.setScale(Math.min(settings.rateScale(), 4), rounding).toPlainString();
        }
        return rateText;
    }

    private String money(Currency currency, BigDecimal amount, int scale, RoundingMode rounding) {
        BigDecimal value = amount == null ? BigDecimal.ZERO : amount;
        return currency.getCurrencyCode() + " " + value.setScale(Math.max(scale, currency.getDefaultFractionDigits()), rounding).toPlainString();
    }

    private String payVarianceText(Currency currency, BigDecimal variance, UserSettings settings) {
        BigDecimal value = variance == null ? BigDecimal.ZERO : variance;
        if (value.signum() == 0) {
            return "On target " + money(currency, BigDecimal.ZERO, settings.moneyScale(), rounding(settings));
        }
        return (value.signum() > 0 ? "Over " : "Less ") + money(currency, value.abs(), settings.moneyScale(), rounding(settings));
    }

    private RoundingMode rounding(UserSettings settings) {
        try {
            return RoundingMode.valueOf(settings.roundingModeName());
        } catch (Exception ignored) {
            return RoundingMode.HALF_UP;
        }
    }

    private void addLine(List<String> lines, String label, String value) {
        if (value != null && !value.isBlank()) {
            lines.add(label + ": " + value.strip());
        }
    }

    private void addPlain(List<String> lines, String value) {
        if (value != null && !value.isBlank()) {
            lines.add(value.strip());
        }
    }

    private JCheckBox checked(String text) {
        return new JCheckBox(text, true);
    }

    private JCheckBox unchecked(String text) {
        return new JCheckBox(text, false);
    }

    private Path ensureExtension(Path path, String extension) {
        String fileName = path.getFileName().toString().toLowerCase();
        return fileName.endsWith(extension) ? path : path.resolveSibling(path.getFileName() + extension);
    }

    private String safeFilePart(String value) {
        String clean = value == null || value.isBlank() ? documentPrefix() + "-document" : value.trim();
        return clean.replaceAll("[^A-Za-z0-9_-]", "-");
    }

    private String escape(String value) {
        return value == null ? "" : value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    private void loadCachedState() {
        loadingCachedState = true;
        try {
            documentTypeBox.setSelectedItem(preferences.get("document.type", TYPE_INVOICE));
            periodBox.setSelectedItem(preferences.get("period", PERIOD_MONTH));
            outputFormatBox.setSelectedItem(preferences.get("output.format", FORMAT_HTML));
            startDateField.setText(preferences.get("start.date", ""));
            endDateField.setText(preferences.get("end.date", ""));
            documentNumberField.setText(preferences.get("document.number", ""));
            readCheck("mini.invoice", miniInvoiceCheck);
            readCheck("print.rate.column", printRateColumnCheck);
            readCheck("print.line.total.column", printLineTotalColumnCheck);
            readCheck("print.accumulated.total.column", printAccumulatedTotalColumnCheck);
            employerNameField.setText(preferences.get("employer.name", ""));
            employerEmailField.setText(preferences.get("employer.email", ""));
            employerAddressArea.setText(preferences.get("employer.address", ""));
            paymentTermsField.setText(preferences.get("payment.terms", DEFAULT_PAYMENT_TERMS));
            notesArea.setText(preferences.get("notes", ""));
            bankNameField.setText(preferences.get("bank.name", ""));
            bankAccountNameField.setText(preferences.get("bank.account.name", ""));
            bankAccountNumberField.setText(preferences.get("bank.account.number", ""));
            bankIbanField.setText(preferences.get("bank.iban", ""));
            bankSwiftField.setText(preferences.get("bank.swift", ""));
            bankAddressArea.setText(preferences.get("bank.address", ""));

            readCheck("from.name", fromNameCheck);
            readCheck("from.role.code", fromRoleCodeCheck);
            readCheck("from.work.email", fromWorkEmailCheck);
            readCheck("from.personal.email", fromPersonalEmailCheck);
            readCheck("from.work.phone", fromWorkPhoneCheck);
            readCheck("from.personal.phone", fromPersonalPhoneCheck);
            readCheck("from.linkedin", fromLinkedInCheck);
            readCheck("from.temp.address", fromTempAddressCheck);
            readCheck("from.permanent.address", fromPermanentAddressCheck);
            readCheck("to.name", toNameCheck);
            readCheck("to.email", toEmailCheck);
            readCheck("to.address", toAddressCheck);
            readCheck("print.terms", printTermsCheck);
            readCheck("print.notes", printNotesCheck);
            readCheck("print.signature", printSignatureCheck);
            readCheck("print.bank.section", printBankSectionCheck);
            readCheck("bank.name.check", bankNameCheck);
            readCheck("bank.account.name.check", bankAccountNameCheck);
            readCheck("bank.account.number.check", bankAccountNumberCheck);
            readCheck("bank.iban.check", bankIbanCheck);
            readCheck("bank.swift.check", bankSwiftCheck);
            readCheck("bank.address.check", bankAddressCheck);
        } finally {
            loadingCachedState = false;
        }
    }

    private void cacheState() {
        if (loadingCachedState) {
            return;
        }
        preferences.put("document.type", String.valueOf(documentTypeBox.getSelectedItem()));
        preferences.put("period", String.valueOf(periodBox.getSelectedItem()));
        preferences.put("output.format", String.valueOf(outputFormatBox.getSelectedItem()));
        preferences.put("start.date", startDateField.getText());
        preferences.put("end.date", endDateField.getText());
        preferences.put("document.number", documentNumberField.getText());
        writeCheck("mini.invoice", miniInvoiceCheck);
        writeCheck("print.rate.column", printRateColumnCheck);
        writeCheck("print.line.total.column", printLineTotalColumnCheck);
        writeCheck("print.accumulated.total.column", printAccumulatedTotalColumnCheck);
        preferences.put("employer.name", employerNameField.getText());
        preferences.put("employer.email", employerEmailField.getText());
        preferences.put("employer.address", employerAddressArea.getText());
        preferences.put("payment.terms", paymentTermsField.getText());
        preferences.put("notes", notesArea.getText());
        preferences.put("bank.name", bankNameField.getText());
        preferences.put("bank.account.name", bankAccountNameField.getText());
        preferences.put("bank.account.number", bankAccountNumberField.getText());
        preferences.put("bank.iban", bankIbanField.getText());
        preferences.put("bank.swift", bankSwiftField.getText());
        preferences.put("bank.address", bankAddressArea.getText());

        writeCheck("from.name", fromNameCheck);
        writeCheck("from.role.code", fromRoleCodeCheck);
        writeCheck("from.work.email", fromWorkEmailCheck);
        writeCheck("from.personal.email", fromPersonalEmailCheck);
        writeCheck("from.work.phone", fromWorkPhoneCheck);
        writeCheck("from.personal.phone", fromPersonalPhoneCheck);
        writeCheck("from.linkedin", fromLinkedInCheck);
        writeCheck("from.temp.address", fromTempAddressCheck);
        writeCheck("from.permanent.address", fromPermanentAddressCheck);
        writeCheck("to.name", toNameCheck);
        writeCheck("to.email", toEmailCheck);
        writeCheck("to.address", toAddressCheck);
        writeCheck("print.terms", printTermsCheck);
        writeCheck("print.notes", printNotesCheck);
        writeCheck("print.signature", printSignatureCheck);
        writeCheck("print.bank.section", printBankSectionCheck);
        writeCheck("bank.name.check", bankNameCheck);
        writeCheck("bank.account.name.check", bankAccountNameCheck);
        writeCheck("bank.account.number.check", bankAccountNumberCheck);
        writeCheck("bank.iban.check", bankIbanCheck);
        writeCheck("bank.swift.check", bankSwiftCheck);
        writeCheck("bank.address.check", bankAddressCheck);
    }

    private void readCheck(String key, JCheckBox checkBox) {
        checkBox.setSelected(preferences.getBoolean(key, checkBox.isSelected()));
    }

    private void writeCheck(String key, JCheckBox checkBox) {
        preferences.putBoolean(key, checkBox.isSelected());
    }
}
