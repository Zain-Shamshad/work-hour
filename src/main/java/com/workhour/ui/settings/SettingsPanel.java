package com.workhour.ui.settings;

import com.workhour.application.usecase.LoadUserSettingsUseCase;
import com.workhour.application.usecase.SaveUserSettingsUseCase;
import com.workhour.domain.settings.UserSettings;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.JSpinner;
import javax.swing.SpinnerNumberModel;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.math.RoundingMode;
import java.nio.file.Path;
import java.time.DayOfWeek;
import java.util.Currency;
import java.util.Objects;
import java.util.function.Consumer;

public final class SettingsPanel extends JPanel {
    private final LoadUserSettingsUseCase loadUserSettingsUseCase;
    private final SaveUserSettingsUseCase saveUserSettingsUseCase;
    private final Consumer<UserSettings> afterSaveCallback;

    private final JTextField baseCurrencyField = new JTextField(8);
    private final JTextField displayCurrencyField = new JTextField(8);
    private final JComboBox<Integer> moneyScaleBox = new JComboBox<>(new Integer[]{0, 1, 2, 3, 4, 5, 6, 7, 8});
    private final JComboBox<Integer> rateScaleBox = new JComboBox<>(new Integer[]{0, 1, 2, 3, 4, 5, 6, 7, 8});
    private final JComboBox<RoundingMode> roundingModeBox = new JComboBox<>(RoundingMode.values());
    private final JComboBox<DayOfWeek> weekStartBox = new JComboBox<>(DayOfWeek.values());
    private final JTextField backupFolderField = new JTextField(38);
    private final JCheckBox autoBackupBeforeRestoreBox = new JCheckBox("Create safety backup before restore");
    private final JComboBox<String> themeBox = new JComboBox<>(new String[]{"LIGHT", "DARK"});
    private final JSpinner expectedHoursPerDayBox = new JSpinner(new SpinnerNumberModel(8.0d, 0.0d, 24.0d, 0.25d));
    private final JTextArea notesArea = new JTextArea(7, 40);

    public SettingsPanel(LoadUserSettingsUseCase loadUserSettingsUseCase, SaveUserSettingsUseCase saveUserSettingsUseCase) {
        this(loadUserSettingsUseCase, saveUserSettingsUseCase, null);
    }

    public SettingsPanel(LoadUserSettingsUseCase loadUserSettingsUseCase, SaveUserSettingsUseCase saveUserSettingsUseCase, Consumer<UserSettings> afterSaveCallback) {
        this.loadUserSettingsUseCase = Objects.requireNonNull(loadUserSettingsUseCase, "loadUserSettingsUseCase cannot be null");
        this.saveUserSettingsUseCase = Objects.requireNonNull(saveUserSettingsUseCase, "saveUserSettingsUseCase cannot be null");
        this.afterSaveCallback = afterSaveCallback;
        buildLayout();
        loadSettings();
    }

    private void buildLayout() {
        setLayout(new BorderLayout(12, 12));
        setBorder(BorderFactory.createEmptyBorder(18, 18, 18, 18));

        JLabel title = new JLabel("Settings");
        title.setFont(title.getFont().deriveFont(Font.BOLD, 22f));

        JButton saveButton = new JButton("Save Settings");
        JButton reloadButton = new JButton("Reload");
        JButton chooseBackupButton = new JButton("Choose Backup Folder");
        saveButton.addActionListener(event -> saveSettings());
        reloadButton.addActionListener(event -> loadSettings());
        chooseBackupButton.addActionListener(event -> chooseBackupFolder());

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        actions.add(reloadButton);
        actions.add(chooseBackupButton);
        actions.add(saveButton);

        JPanel header = new JPanel(new BorderLayout(8, 8));
        header.add(title, BorderLayout.WEST);
        header.add(actions, BorderLayout.EAST);

        add(header, BorderLayout.NORTH);
        add(buildForm(), BorderLayout.CENTER);
        add(buildNotes(), BorderLayout.SOUTH);
    }

    private JPanel buildForm() {
        JPanel form = new JPanel(new GridBagLayout());
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(6, 6, 6, 6);
        gbc.anchor = GridBagConstraints.WEST;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.weightx = 0;

        int row = 0;
        addRow(form, gbc, row++, "Base currency", baseCurrencyField);
        addRow(form, gbc, row++, "Display currency", displayCurrencyField);
        addRow(form, gbc, row++, "Money amount decimals", moneyScaleBox);
        addRow(form, gbc, row++, "Rate decimals", rateScaleBox);
        addRow(form, gbc, row++, "Rounding mode", roundingModeBox);
        addRow(form, gbc, row++, "Week starts on", weekStartBox);
        addRow(form, gbc, row++, "Backup folder", backupFolderField);
        addRow(form, gbc, row++, "Restore safety", autoBackupBeforeRestoreBox);
        addRow(form, gbc, row++, "Expected hours per work day", expectedHoursPerDayBox);
        addRow(form, gbc, row, "Preferred theme", themeBox);
        return form;
    }

    private JPanel buildNotes() {
        JPanel panel = new JPanel(new BorderLayout(8, 8));
        notesArea.setEditable(false);
        notesArea.setLineWrap(true);
        notesArea.setWrapStyleWord(true);
        notesArea.setText("Settings are persisted in the local WorkHour database. Expected hours per day here are the global fallback; each Profile can override its own expected daily hours. Payroll reports use money/rate decimals from here, and Settings theme is loaded on the next startup.");
        panel.add(new JLabel("Notes"), BorderLayout.NORTH);
        panel.add(notesArea, BorderLayout.CENTER);
        return panel;
    }

    private void addRow(JPanel form, GridBagConstraints gbc, int row, String label, java.awt.Component component) {
        gbc.gridx = 0;
        gbc.gridy = row;
        gbc.weightx = 0;
        form.add(new JLabel(label), gbc);
        gbc.gridx = 1;
        gbc.weightx = 1;
        form.add(component, gbc);
    }

    private void loadSettings() {
        try {
            UserSettings settings = loadUserSettingsUseCase.execute();
            baseCurrencyField.setText(settings.baseCurrency().getCurrencyCode());
            displayCurrencyField.setText(settings.displayCurrency().getCurrencyCode());
            moneyScaleBox.setSelectedItem(settings.moneyScale());
            rateScaleBox.setSelectedItem(settings.rateScale());
            roundingModeBox.setSelectedItem(RoundingMode.valueOf(settings.roundingModeName()));
            weekStartBox.setSelectedItem(settings.weekStartDay());
            backupFolderField.setText(settings.backupFolder().toString());
            autoBackupBeforeRestoreBox.setSelected(settings.autoBackupBeforeRestore());
            themeBox.setSelectedItem(settings.themeName());
            expectedHoursPerDayBox.setValue(settings.expectedWorkMinutesPerDay() / 60.0d);
            notesArea.setText("Settings loaded. Changes are saved only when you click Save Settings.");
        } catch (Exception exception) {
            JOptionPane.showMessageDialog(this, exception.getMessage(), "Settings load error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void saveSettings() {
        try {
            UserSettings settings = new UserSettings(
                    Currency.getInstance(baseCurrencyField.getText().trim().toUpperCase()),
                    Currency.getInstance(displayCurrencyField.getText().trim().toUpperCase()),
                    (Integer) moneyScaleBox.getSelectedItem(),
                    (Integer) rateScaleBox.getSelectedItem(),
                    ((RoundingMode) roundingModeBox.getSelectedItem()).name(),
                    (DayOfWeek) weekStartBox.getSelectedItem(),
                    Path.of(backupFolderField.getText().trim()),
                    autoBackupBeforeRestoreBox.isSelected(),
                    String.valueOf(themeBox.getSelectedItem()),
                    expectedMinutesPerDay(),
                    loadUserSettingsUseCase.execute().currentProfileId()
            );
            saveUserSettingsUseCase.execute(settings);
            if (afterSaveCallback != null) {
                afterSaveCallback.accept(settings);
            }
            notesArea.setText("Settings saved successfully. Audit log entry was written. Theme changes are applied immediately; currency, amount decimals, and rate decimals are used the next time reports calculate.");
            JOptionPane.showMessageDialog(this, "Settings saved.");
        } catch (Exception exception) {
            JOptionPane.showMessageDialog(this, exception.getMessage(), "Settings save error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private int expectedMinutesPerDay() {
        Object value = expectedHoursPerDayBox.getValue();
        double hours = value instanceof Number number ? number.doubleValue() : Double.parseDouble(String.valueOf(value));
        return (int) Math.round(hours * 60.0d);
    }

    private void chooseBackupFolder() {
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("Choose Backup Folder");
        chooser.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
        if (!backupFolderField.getText().isBlank()) {
            chooser.setSelectedFile(Path.of(backupFolderField.getText().trim()).toFile());
        }
        if (chooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
            backupFolderField.setText(chooser.getSelectedFile().toPath().toAbsolutePath().normalize().toString());
        }
    }
}
