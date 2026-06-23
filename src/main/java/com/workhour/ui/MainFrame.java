package com.workhour.ui;

import com.workhour.application.usecase.ApproveImportBatchUseCase;
import com.workhour.application.usecase.CorrectImportEntryUseCase;
import com.workhour.application.usecase.LoadImportReviewUseCase;
import com.workhour.application.usecase.LoadWeeklyTimesheetUseCase;
import com.workhour.application.usecase.LoadMonthlyCalendarUseCase;
import com.workhour.application.usecase.LoadPayrollReportUseCase;
import com.workhour.application.usecase.LoadRatePeriodsUseCase;
import com.workhour.application.usecase.SaveRatePeriodUseCase;
import com.workhour.application.usecase.LoadCurrencyRatesUseCase;
import com.workhour.application.usecase.SaveCurrencyRateUseCase;
import com.workhour.application.usecase.LoadWorkTagsUseCase;
import com.workhour.application.usecase.SaveWorkTagUseCase;
import com.workhour.application.usecase.DeactivateWorkTagUseCase;
import com.workhour.application.usecase.LoadHolidaysUseCase;
import com.workhour.application.usecase.SaveHolidayUseCase;
import com.workhour.application.usecase.DeactivateHolidayUseCase;
import com.workhour.application.usecase.ApplyHolidayToTimesheetUseCase;
import com.workhour.application.usecase.LoadAuditLogsUseCase;
import com.workhour.application.usecase.BackupDatabaseUseCase;
import com.workhour.application.usecase.RestoreDatabaseBackupUseCase;
import com.workhour.application.usecase.LoadUserSettingsUseCase;
import com.workhour.application.usecase.SaveUserSettingsUseCase;
import com.workhour.application.usecase.LoadYearlyDashboardUseCase;
import com.workhour.application.usecase.PreviewFolderImportUseCase;
import com.workhour.application.usecase.SaveImportDraftUseCase;
import com.workhour.application.usecase.SaveWeeklyEntryUseCase;
import com.workhour.application.usecase.RunSystemHealthCheckUseCase;
import com.workhour.application.usecase.LoadProfilesUseCase;
import com.workhour.application.usecase.SaveProfileUseCase;
import com.workhour.application.usecase.DeactivateProfileUseCase;
import com.workhour.application.usecase.SwitchProfileUseCase;
import com.workhour.application.usecase.LoadDashboardSummaryUseCase;
import com.workhour.application.usecase.LoadBusinessReportUseCase;
import com.workhour.application.usecase.LoadAttachmentsUseCase;
import com.workhour.application.usecase.SaveAttachmentUseCase;
import com.workhour.domain.importing.FolderImportPreview;
import com.workhour.domain.importing.ImportDraftFileResult;
import com.workhour.domain.importing.ImportDraftSaveResult;
import com.workhour.domain.importing.ImportFileStatus;
import com.workhour.domain.importing.ParsedTimesheetFile;
import com.workhour.domain.validation.ValidationIssue;
import com.workhour.domain.settings.UserSettings;
import com.workhour.infrastructure.database.DatabaseManager;
import com.workhour.infrastructure.importer.HoursFolderImporter;
import com.workhour.infrastructure.repository.JdbcImportDraftRepository;
import com.workhour.infrastructure.repository.JdbcImportReviewRepository;
import com.workhour.infrastructure.repository.JdbcWorkEntryRepository;
import com.workhour.infrastructure.repository.JdbcRatePeriodRepository;
import com.workhour.infrastructure.repository.JdbcCurrencyConversionRateRepository;
import com.workhour.infrastructure.repository.JdbcWorkTagRepository;
import com.workhour.infrastructure.repository.JdbcHolidayRepository;
import com.workhour.infrastructure.repository.JdbcAuditLogRepository;
import com.workhour.infrastructure.repository.JdbcUserSettingsRepository;
import com.workhour.infrastructure.repository.JdbcSystemHealthRepository;
import com.workhour.infrastructure.repository.JdbcProfileRepository;
import com.workhour.infrastructure.repository.JdbcBusinessReportRepository;
import com.workhour.infrastructure.repository.JdbcRecordAttachmentRepository;
import com.workhour.infrastructure.backup.H2DatabaseBackupRepository;
import com.workhour.ui.dashboard.DashboardPanel;
import com.workhour.ui.profile.ProfileManagementPanel;
import com.workhour.ui.reports.BusinessReportsPanel;
import com.workhour.ui.reports.IncomeReportPanel;
import com.workhour.ui.attachments.AttachmentManagementPanel;
import com.workhour.ui.billing.BillingDocumentPanel;
import com.workhour.domain.profile.Profile;
import com.workhour.ui.components.SummaryCard;
import com.workhour.ui.imports.ImportReviewPanel;
import com.workhour.ui.calendar.MonthlyCalendarPanel;
import com.workhour.ui.payroll.PayrollReportPanel;
import com.workhour.ui.payroll.RateManagementPanel;
import com.workhour.ui.payroll.CurrencyManagementPanel;
import com.workhour.ui.configuration.TagManagementPanel;
import com.workhour.ui.configuration.HolidayManagementPanel;
import com.workhour.ui.audit.AuditLogPanel;
import com.workhour.ui.backup.BackupRestorePanel;
import com.workhour.ui.settings.SettingsPanel;
import com.workhour.ui.diagnostics.SystemHealthPanel;
import com.workhour.ui.shortcut.KeyboardShortcutInstaller;
import com.workhour.ui.theme.AppTheme;
import com.workhour.ui.timesheet.WeeklyTimesheetPanel;
import com.workhour.ui.yearly.YearlyDashboardPanel;
import com.workhour.ui.theme.ThemeManager;
import com.workhour.ui.util.AppIconFactory;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JMenu;
import javax.swing.JMenuBar;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JToggleButton;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.WindowConstants;
import javax.swing.KeyStroke;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.nio.file.Path;
import java.util.concurrent.ExecutionException;

public final class MainFrame extends JFrame {

    private final JPanel contentPanel = new JPanel(new BorderLayout(12, 12));
    private final JToggleButton themeSwitch = new JToggleButton("Dark");
    private final PreviewFolderImportUseCase previewFolderImportUseCase =
            new PreviewFolderImportUseCase(new HoursFolderImporter());
    private final DatabaseManager databaseManager = DatabaseManager.defaultDatabase();
    private final SaveImportDraftUseCase saveImportDraftUseCase =
            new SaveImportDraftUseCase(new JdbcImportDraftRepository(databaseManager));
    private final JdbcImportReviewRepository importReviewRepository = new JdbcImportReviewRepository(databaseManager);
    private final JdbcWorkEntryRepository workEntryRepository = new JdbcWorkEntryRepository(databaseManager);
    private final JdbcRatePeriodRepository ratePeriodRepository = new JdbcRatePeriodRepository(databaseManager);
    private final JdbcCurrencyConversionRateRepository currencyRateRepository = new JdbcCurrencyConversionRateRepository(databaseManager);
    private final JdbcWorkTagRepository workTagRepository = new JdbcWorkTagRepository(databaseManager);
    private final JdbcHolidayRepository holidayRepository = new JdbcHolidayRepository(databaseManager);
    private final JdbcAuditLogRepository auditLogRepository = new JdbcAuditLogRepository(databaseManager);
    private final JdbcUserSettingsRepository userSettingsRepository = new JdbcUserSettingsRepository(databaseManager);
    private final JdbcSystemHealthRepository systemHealthRepository = new JdbcSystemHealthRepository(databaseManager);
    private final JdbcProfileRepository profileRepository = new JdbcProfileRepository(databaseManager);
    private final JdbcBusinessReportRepository businessReportRepository = new JdbcBusinessReportRepository(databaseManager);
    private final JdbcRecordAttachmentRepository recordAttachmentRepository = new JdbcRecordAttachmentRepository(databaseManager);
    private final H2DatabaseBackupRepository databaseBackupRepository = new H2DatabaseBackupRepository(databaseManager);
    private final LoadImportReviewUseCase loadImportReviewUseCase = new LoadImportReviewUseCase(importReviewRepository);
    private final ApproveImportBatchUseCase approveImportBatchUseCase = new ApproveImportBatchUseCase(importReviewRepository);
    private final CorrectImportEntryUseCase correctImportEntryUseCase = new CorrectImportEntryUseCase(importReviewRepository);
    private final LoadWeeklyTimesheetUseCase loadWeeklyTimesheetUseCase = new LoadWeeklyTimesheetUseCase(workEntryRepository, userSettingsRepository);
    private final SaveWeeklyEntryUseCase saveWeeklyEntryUseCase = new SaveWeeklyEntryUseCase(workEntryRepository);
    private final LoadMonthlyCalendarUseCase loadMonthlyCalendarUseCase = new LoadMonthlyCalendarUseCase(workEntryRepository, userSettingsRepository);
    private final LoadYearlyDashboardUseCase loadYearlyDashboardUseCase = new LoadYearlyDashboardUseCase(workEntryRepository, userSettingsRepository);
    private final LoadPayrollReportUseCase loadPayrollReportUseCase = new LoadPayrollReportUseCase(workEntryRepository, ratePeriodRepository, currencyRateRepository, workTagRepository, userSettingsRepository, profileRepository);
    private final LoadRatePeriodsUseCase loadRatePeriodsUseCase = new LoadRatePeriodsUseCase(ratePeriodRepository);
    private final SaveRatePeriodUseCase saveRatePeriodUseCase = new SaveRatePeriodUseCase(ratePeriodRepository);
    private final LoadCurrencyRatesUseCase loadCurrencyRatesUseCase = new LoadCurrencyRatesUseCase(currencyRateRepository);
    private final SaveCurrencyRateUseCase saveCurrencyRateUseCase = new SaveCurrencyRateUseCase(currencyRateRepository);
    private final LoadWorkTagsUseCase loadWorkTagsUseCase = new LoadWorkTagsUseCase(workTagRepository);
    private final SaveWorkTagUseCase saveWorkTagUseCase = new SaveWorkTagUseCase(workTagRepository);
    private final DeactivateWorkTagUseCase deactivateWorkTagUseCase = new DeactivateWorkTagUseCase(workTagRepository);
    private final LoadHolidaysUseCase loadHolidaysUseCase = new LoadHolidaysUseCase(holidayRepository);
    private final SaveHolidayUseCase saveHolidayUseCase = new SaveHolidayUseCase(holidayRepository);
    private final DeactivateHolidayUseCase deactivateHolidayUseCase = new DeactivateHolidayUseCase(holidayRepository);
    private final ApplyHolidayToTimesheetUseCase applyHolidayToTimesheetUseCase = new ApplyHolidayToTimesheetUseCase(workEntryRepository);
    private final LoadAuditLogsUseCase loadAuditLogsUseCase = new LoadAuditLogsUseCase(auditLogRepository);
    private final BackupDatabaseUseCase backupDatabaseUseCase = new BackupDatabaseUseCase(databaseBackupRepository);
    private final RestoreDatabaseBackupUseCase restoreDatabaseBackupUseCase = new RestoreDatabaseBackupUseCase(databaseBackupRepository);
    private final LoadUserSettingsUseCase loadUserSettingsUseCase = new LoadUserSettingsUseCase(userSettingsRepository);
    private final SaveUserSettingsUseCase saveUserSettingsUseCase = new SaveUserSettingsUseCase(userSettingsRepository);
    private final RunSystemHealthCheckUseCase runSystemHealthCheckUseCase = new RunSystemHealthCheckUseCase(systemHealthRepository);
    private final LoadProfilesUseCase loadProfilesUseCase = new LoadProfilesUseCase(profileRepository);
    private final SaveProfileUseCase saveProfileUseCase = new SaveProfileUseCase(profileRepository);
    private final DeactivateProfileUseCase deactivateProfileUseCase = new DeactivateProfileUseCase(profileRepository);
    private final SwitchProfileUseCase switchProfileUseCase = new SwitchProfileUseCase(profileRepository, userSettingsRepository);
    private final LoadDashboardSummaryUseCase loadDashboardSummaryUseCase = new LoadDashboardSummaryUseCase(workEntryRepository, userSettingsRepository, profileRepository, loadPayrollReportUseCase);
    private final LoadBusinessReportUseCase loadBusinessReportUseCase = new LoadBusinessReportUseCase(businessReportRepository);
    private final LoadAttachmentsUseCase loadAttachmentsUseCase = new LoadAttachmentsUseCase(recordAttachmentRepository);
    private final SaveAttachmentUseCase saveAttachmentUseCase = new SaveAttachmentUseCase(recordAttachmentRepository);
    private final JComboBox<Profile> profileBox = new JComboBox<>();
    private boolean updatingProfileBox;

    private Path selectedImportFolder;
    private FolderImportPreview lastImportPreview;

    public MainFrame() {
        super("WorkHour");
        initializePreferredTheme();
        setIconImages(AppIconFactory.windowIcons());
        setDefaultCloseOperation(WindowConstants.EXIT_ON_CLOSE);
        setMinimumSize(new Dimension(1180, 720));
        setLocationRelativeTo(null);
        setJMenuBar(buildMenuBar());

        buildLayout();
        installKeyboardShortcuts();

        pack();
        setExtendedState(JFrame.MAXIMIZED_BOTH);
    }

    private void buildLayout() {
        JPanel root = new JPanel(new BorderLayout());
        root.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));

        root.add(buildTopBar(), BorderLayout.NORTH);
        root.add(buildSidebar(), BorderLayout.WEST);
        root.add(contentPanel, BorderLayout.CENTER);

        setContentPane(root);

        showDashboard();
    }

    private JMenuBar buildMenuBar() {
        JMenuBar menuBar = new JMenuBar();

        JMenu fileMenu = new JMenu("File");
        fileMenu.add(menuItem("Dashboard", KeyEvent.VK_1, this::showDashboard));
        fileMenu.add(menuItem("Backup / Restore", KeyEvent.VK_B, this::showBackupRestore));
        fileMenu.add(menuItem("Settings", KeyEvent.VK_COMMA, this::showSettings));
        fileMenu.addSeparator();
        fileMenu.add(menuItem("Exit", KeyEvent.VK_Q, this::dispose));

        JMenu viewMenu = new JMenu("View");
        viewMenu.add(menuItem("Weekly Timesheet", KeyEvent.VK_2, this::showWeeklyTimesheet));
        viewMenu.add(menuItem("Monthly Calendar", KeyEvent.VK_3, this::showMonthlyCalendar));
        viewMenu.add(menuItem("Yearly Dashboard", KeyEvent.VK_4, this::showYearlyDashboard));
        viewMenu.add(menuItem("Payroll Reports", KeyEvent.VK_5, this::showPayrollReports));
        viewMenu.add(menuItem("Folder Import", KeyEvent.VK_I, this::showFolderImport));
        viewMenu.add(menuItem("Import Review", KeyEvent.VK_R, this::showImportReview));
        viewMenu.add(menuItem("Business Reports", KeyEvent.VK_6, this::showBusinessReports));
        viewMenu.add(menuItem("Income Report", KeyEvent.VK_7, this::showIncomeReport));
        viewMenu.add(menuItem("Billing Documents", KeyEvent.VK_8, this::showBillingDocuments));
        viewMenu.add(menuItem("Attachments", KeyEvent.VK_9, this::showAttachments));
        viewMenu.addSeparator();
        viewMenu.add(menuItem("Toggle Light/Dark Theme", KeyEvent.VK_L, this::switchTheme));

        JMenu helpMenu = new JMenu("Help");
        helpMenu.add(menuItem("System Health", KeyEvent.VK_H, this::showSystemHealth));
        helpMenu.add(menuItem("Keyboard Shortcuts", KeyEvent.VK_SLASH, this::showKeyboardShortcuts));

        menuBar.add(fileMenu);
        menuBar.add(viewMenu);
        menuBar.add(helpMenu);
        return menuBar;
    }

    private JMenuItem menuItem(String text, int keyCode, Runnable action) {
        JMenuItem item = new JMenuItem(text);
        item.setAccelerator(KeyStroke.getKeyStroke(keyCode, InputEvent.CTRL_DOWN_MASK));
        item.addActionListener(event -> action.run());
        return item;
    }

    private void installKeyboardShortcuts() {
        KeyboardShortcutInstaller shortcuts = new KeyboardShortcutInstaller(getRootPane());
        shortcuts.bind("dashboard", KeyStroke.getKeyStroke(KeyEvent.VK_1, InputEvent.CTRL_DOWN_MASK), this::showDashboard);
        shortcuts.bind("weekly", KeyStroke.getKeyStroke(KeyEvent.VK_2, InputEvent.CTRL_DOWN_MASK), this::showWeeklyTimesheet);
        shortcuts.bind("monthly", KeyStroke.getKeyStroke(KeyEvent.VK_3, InputEvent.CTRL_DOWN_MASK), this::showMonthlyCalendar);
        shortcuts.bind("yearly", KeyStroke.getKeyStroke(KeyEvent.VK_4, InputEvent.CTRL_DOWN_MASK), this::showYearlyDashboard);
        shortcuts.bind("payroll", KeyStroke.getKeyStroke(KeyEvent.VK_5, InputEvent.CTRL_DOWN_MASK), this::showPayrollReports);
        shortcuts.bind("folderImport", KeyStroke.getKeyStroke(KeyEvent.VK_I, InputEvent.CTRL_DOWN_MASK), this::showFolderImport);
        shortcuts.bind("importReview", KeyStroke.getKeyStroke(KeyEvent.VK_R, InputEvent.CTRL_DOWN_MASK), this::showImportReview);
        shortcuts.bind("businessReports", KeyStroke.getKeyStroke(KeyEvent.VK_6, InputEvent.CTRL_DOWN_MASK), this::showBusinessReports);
        shortcuts.bind("incomeReport", KeyStroke.getKeyStroke(KeyEvent.VK_7, InputEvent.CTRL_DOWN_MASK), this::showIncomeReport);
        shortcuts.bind("billingDocuments", KeyStroke.getKeyStroke(KeyEvent.VK_8, InputEvent.CTRL_DOWN_MASK), this::showBillingDocuments);
        shortcuts.bind("attachments", KeyStroke.getKeyStroke(KeyEvent.VK_9, InputEvent.CTRL_DOWN_MASK), this::showAttachments);
        shortcuts.bind("backupRestore", KeyStroke.getKeyStroke(KeyEvent.VK_B, InputEvent.CTRL_DOWN_MASK), this::showBackupRestore);
        shortcuts.bind("settings", KeyStroke.getKeyStroke(KeyEvent.VK_COMMA, InputEvent.CTRL_DOWN_MASK), this::showSettings);
        shortcuts.bind("theme", KeyStroke.getKeyStroke(KeyEvent.VK_L, InputEvent.CTRL_DOWN_MASK), this::switchTheme);
        shortcuts.bind("systemHealth", KeyStroke.getKeyStroke(KeyEvent.VK_H, InputEvent.CTRL_DOWN_MASK), this::showSystemHealth);
        shortcuts.bind("help", KeyStroke.getKeyStroke(KeyEvent.VK_SLASH, InputEvent.CTRL_DOWN_MASK), this::showKeyboardShortcuts);
    }

    private void reloadProfileBox() {
        try {
            updatingProfileBox = true;
            profileBox.removeAllItems();
            UserSettings settings = loadUserSettingsUseCase.execute();
            Profile selected = null;
            for (Profile profile : loadProfilesUseCase.execute()) {
                profileBox.addItem(profile);
                if (profile.id().equals(settings.currentProfileId())) {
                    selected = profile;
                }
            }
            if (selected != null) {
                profileBox.setSelectedItem(selected);
            }
        } catch (Exception ignored) {
            // The rest of the app can still run if the profile selector cannot refresh.
        } finally {
            updatingProfileBox = false;
        }
    }

    private void switchProfileFromCombo() {
        if (updatingProfileBox) {
            return;
        }
        Profile selected = (Profile) profileBox.getSelectedItem();
        if (selected == null) {
            return;
        }
        try {
            switchProfileUseCase.execute(selected.id());
            showDashboard();
        } catch (Exception exception) {
            JOptionPane.showMessageDialog(this, exception.getMessage(), "Profile switch error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void showKeyboardShortcuts() {
        JOptionPane.showMessageDialog(this,
                "Ctrl+1  Dashboard\n" +
                        "Ctrl+2  Weekly Timesheet\n" +
                        "Ctrl+3  Monthly Calendar\n" +
                        "Ctrl+4  Yearly Dashboard\n" +
                        "Ctrl+5  Payroll Reports\n" +
                        "Ctrl+I  Folder Import\n" +
                        "Ctrl+R  Import Review\n" +
                        "Ctrl+6  Business Reports\n" +
                        "Ctrl+7  Income Report\n" +
                        "Ctrl+8  Billing Documents\n" +
                        "Ctrl+9  Attachments\n" +
                        "Ctrl+B  Backup / Restore\n" +
                        "Ctrl+,  Settings\n" +
                        "Ctrl+L  Toggle theme\n" +
                        "Ctrl+H  System health\n" +
                        "Ctrl+/  Keyboard shortcuts",
                "WorkHour Keyboard Shortcuts",
                JOptionPane.INFORMATION_MESSAGE);
    }

    private void initializePreferredTheme() {
        try {
            AppTheme preferredTheme = AppTheme.fromName(loadUserSettingsUseCase.execute().themeName());
            ThemeManager.applyTheme(preferredTheme);
            syncThemeSwitch(preferredTheme);
        } catch (Exception exception) {
            ThemeManager.applyTheme(AppTheme.DARK);
            syncThemeSwitch(AppTheme.DARK);
        }
    }

    private void syncThemeSwitch(AppTheme theme) {
        boolean dark = theme == AppTheme.DARK;
        themeSwitch.setSelected(dark);
        themeSwitch.setText(dark ? "Light" : "Dark");
    }

    private JPanel buildTopBar() {
        JPanel panel = new JPanel(new BorderLayout(12, 0));
        panel.setBorder(BorderFactory.createEmptyBorder(0, 0, 12, 0));

        JLabel title = new JLabel("WorkHour");
        title.setFont(title.getFont().deriveFont(Font.BOLD, 24f));

        JLabel subtitle = new JLabel("Payroll-grade work hour tracking");
        subtitle.setHorizontalAlignment(SwingConstants.RIGHT);

        JPanel rightPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        themeSwitch.addActionListener(event -> switchTheme());
        profileBox.setPrototypeDisplayValue(new Profile(com.workhour.domain.settings.UserSettings.DEFAULT_PROFILE_ID, "Default Profile     ", "", true));
        profileBox.addActionListener(event -> switchProfileFromCombo());
        reloadProfileBox();
        rightPanel.add(subtitle);
        rightPanel.add(new JLabel("Profile:"));
        rightPanel.add(profileBox);
        rightPanel.add(themeSwitch);

        panel.add(title, BorderLayout.WEST);
        panel.add(rightPanel, BorderLayout.EAST);

        return panel;
    }

    private JPanel buildSidebar() {
        JPanel panel = new JPanel(new GridLayout(0, 1, 0, 8));
        panel.setPreferredSize(new Dimension(220, 0));
        panel.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, 12));

        panel.add(navButton("Dashboard"));
        panel.add(navButton("Weekly Timesheet"));
        panel.add(navButton("Monthly Calendar"));
        panel.add(navButton("Yearly Dashboard"));
        panel.add(navButton("Payroll Reports"));
        panel.add(navButton("Folder Import"));
        panel.add(navButton("Import Review"));
        panel.add(navButton("Profiles"));
        panel.add(navButton("Business Reports"));
        panel.add(navButton("Income Report"));
        panel.add(navButton("Billing Documents"));
        panel.add(navButton("Attachments"));
        panel.add(navButton("Rates"));
        panel.add(navButton("Currency"));
        panel.add(navButton("Tags"));
        panel.add(navButton("Holidays"));
        panel.add(navButton("Audit Log"));
        panel.add(navButton("Backup / Restore"));
        panel.add(navButton("System Health"));
        panel.add(navButton("Settings"));

        return panel;
    }

    private JButton navButton(String text) {
        JButton button = new JButton(text);
        button.setHorizontalAlignment(SwingConstants.LEFT);
        button.setToolTipText(shortcutTooltip(text));
        button.addActionListener(event -> {
            if ("Dashboard".equals(text)) {
                showDashboard();
            } else if ("Weekly Timesheet".equals(text)) {
                showWeeklyTimesheet();
            } else if ("Monthly Calendar".equals(text)) {
                showMonthlyCalendar();
            } else if ("Yearly Dashboard".equals(text)) {
                showYearlyDashboard();
            } else if ("Payroll Reports".equals(text)) {
                showPayrollReports();
            } else if ("Rates".equals(text)) {
                showRates();
            } else if ("Currency".equals(text)) {
                showCurrency();
            } else if ("Folder Import".equals(text)) {
                showFolderImport();
            } else if ("Import Review".equals(text)) {
                showImportReview();
            } else if ("Profiles".equals(text)) {
                showProfiles();
            } else if ("Business Reports".equals(text)) {
                showBusinessReports();
            } else if ("Income Report".equals(text)) {
                showIncomeReport();
            } else if ("Billing Documents".equals(text)) {
                showBillingDocuments();
            } else if ("Attachments".equals(text)) {
                showAttachments();
            } else if ("Tags".equals(text)) {
                showTags();
            } else if ("Holidays".equals(text)) {
                showHolidays();
            } else if ("Audit Log".equals(text)) {
                showAuditLog();
            } else if ("Backup / Restore".equals(text)) {
                showBackupRestore();
            } else if ("System Health".equals(text)) {
                showSystemHealth();
            } else if ("Settings".equals(text)) {
                showSettings();
            } else {
                showPlaceholder(text);
            }
        });
        return button;
    }


    private String shortcutTooltip(String screenName) {
        return switch (screenName) {
            case "Dashboard" -> "Ctrl+1";
            case "Weekly Timesheet" -> "Ctrl+2";
            case "Monthly Calendar" -> "Ctrl+3";
            case "Yearly Dashboard" -> "Ctrl+4";
            case "Payroll Reports" -> "Ctrl+5";
            case "Folder Import" -> "Ctrl+I";
            case "Import Review" -> "Ctrl+R";
            case "Business Reports" -> "Ctrl+6";
            case "Income Report" -> "Ctrl+7";
            case "Billing Documents" -> "Ctrl+8";
            case "Attachments" -> "Ctrl+9";
            case "Backup / Restore" -> "Ctrl+B";
            case "System Health" -> "Ctrl+H";
            case "Settings" -> "Ctrl+,";
            default -> "";
        };
    }

    private void showDashboard() {
        contentPanel.removeAll();
        contentPanel.add(new DashboardPanel(loadDashboardSummaryUseCase, this::showWeeklyTimesheet, this::showMonthlyCalendar, this::showPayrollReports), BorderLayout.CENTER);
        refreshContent();
    }

    private void showFolderImport() {
        contentPanel.removeAll();

        JPanel screen = new JPanel(new BorderLayout(12, 12));
        screen.setBorder(BorderFactory.createEmptyBorder(18, 18, 18, 18));

        JLabel title = new JLabel("Folder Import Preview");
        title.setFont(title.getFont().deriveFont(Font.BOLD, 22f));

        JLabel description = new JLabel("Select your Hours root folder. The parser scans .txt files, skips receipt images, validates totals, and stores imports as safe database drafts.");

        JLabel selectedFolderLabel = new JLabel("No folder selected");
        JButton chooseButton = new JButton("Choose Hours Folder");
        JButton previewButton = new JButton("Preview Import");
        JButton saveDraftButton = new JButton("Save Draft");
        previewButton.setEnabled(false);
        saveDraftButton.setEnabled(lastImportPreview != null && lastImportPreview.totalTextFiles() > 0);

        JTextArea output = new JTextArea();
        output.setEditable(false);
        output.setLineWrap(false);
        output.setText("Choose the Hours folder to preview imports. No uncertain records will be saved to final work entries at this stage.");

        chooseButton.addActionListener(event -> {
            JFileChooser chooser = new JFileChooser();
            chooser.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
            chooser.setDialogTitle("Select Hours Root Folder");
            int result = chooser.showOpenDialog(this);
            if (result == JFileChooser.APPROVE_OPTION) {
                selectedImportFolder = chooser.getSelectedFile().toPath();
                selectedFolderLabel.setText(selectedImportFolder.toString());
                previewButton.setEnabled(true);
                saveDraftButton.setEnabled(false);
                lastImportPreview = null;
                output.setText("Folder selected. Click Preview Import to validate files before saving an import draft.");
            }
        });

        previewButton.addActionListener(event -> runImportPreview(previewButton, saveDraftButton, output));
        saveDraftButton.addActionListener(event -> runSaveDraft(saveDraftButton, output));

        JPanel header = new JPanel(new BorderLayout(8, 8));
        JPanel headerText = new JPanel(new GridLayout(0, 1, 0, 4));
        headerText.add(title);
        headerText.add(description);
        headerText.add(selectedFolderLabel);

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        actions.add(chooseButton);
        actions.add(previewButton);
        actions.add(saveDraftButton);

        header.add(headerText, BorderLayout.CENTER);
        header.add(actions, BorderLayout.EAST);

        screen.add(header, BorderLayout.NORTH);
        screen.add(new JScrollPane(output), BorderLayout.CENTER);

        contentPanel.add(screen, BorderLayout.CENTER);
        refreshContent();
    }

    private void runImportPreview(JButton previewButton, JButton saveDraftButton, JTextArea output) {
        if (selectedImportFolder == null) {
            JOptionPane.showMessageDialog(this, "Select the Hours folder first.");
            return;
        }

        previewButton.setEnabled(false);
        saveDraftButton.setEnabled(false);
        output.setText("Scanning and validating files...\n");

        SwingWorker<FolderImportPreview, Void> worker = new SwingWorker<>() {
            @Override
            protected FolderImportPreview doInBackground() {
                return previewFolderImportUseCase.execute(selectedImportFolder);
            }

            @Override
            protected void done() {
                previewButton.setEnabled(true);
                try {
                    lastImportPreview = get();
                    output.setText(formatPreview(lastImportPreview));
                    saveDraftButton.setEnabled(lastImportPreview.totalTextFiles() > 0);
                } catch (InterruptedException exception) {
                    Thread.currentThread().interrupt();
                    output.setText("Import preview was interrupted.");
                } catch (ExecutionException exception) {
                    lastImportPreview = null;
                    saveDraftButton.setEnabled(false);
                    output.setText("Import preview failed: " + exception.getCause().getMessage());
                }
            }
        };
        worker.execute();
    }

    private void runSaveDraft(JButton saveDraftButton, JTextArea output) {
        if (lastImportPreview == null) {
            JOptionPane.showMessageDialog(this, "Preview the folder before saving a draft.");
            return;
        }

        saveDraftButton.setEnabled(false);
        output.append("\n\nSaving database import draft...\n");

        SwingWorker<ImportDraftSaveResult, Void> worker = new SwingWorker<>() {
            @Override
            protected ImportDraftSaveResult doInBackground() {
                return saveImportDraftUseCase.execute(lastImportPreview);
            }

            @Override
            protected void done() {
                try {
                    ImportDraftSaveResult result = get();
                    output.append(formatDraftSaveResult(result));
                    saveDraftButton.setEnabled(true);
                } catch (InterruptedException exception) {
                    Thread.currentThread().interrupt();
                    output.append("\nSaving draft was interrupted.\n");
                    saveDraftButton.setEnabled(true);
                } catch (ExecutionException exception) {
                    output.append("\nSaving draft failed. No partial import was committed: " + exception.getCause().getMessage() + "\n");
                    saveDraftButton.setEnabled(true);
                }
            }
        };
        worker.execute();
    }

    private String formatPreview(FolderImportPreview preview) {
        StringBuilder builder = new StringBuilder();
        builder.append("Root folder: ").append(preview.rootFolder()).append('\n');
        builder.append("Text files parsed: ").append(preview.totalTextFiles()).append('\n');
        builder.append("Entries parsed: ").append(preview.totalEntries()).append('\n');
        builder.append("Success: ").append(preview.countByStatus(ImportFileStatus.SUCCESS)).append('\n');
        builder.append("Warning: ").append(preview.countByStatus(ImportFileStatus.WARNING)).append('\n');
        builder.append("Needs review: ").append(preview.countByStatus(ImportFileStatus.NEEDS_REVIEW)).append('\n');
        builder.append("Failed: ").append(preview.countByStatus(ImportFileStatus.FAILED)).append("\n\n");
        builder.append("Save Draft behavior:\n");
        builder.append("- SUCCESS/WARNING files are staged as draft-ready entries.\n");
        builder.append("- NEEDS_REVIEW/FAILED files are stored for review only and are not posted to final work entries.\n");
        builder.append("- Exact duplicate source files are skipped using path + content hash.\n\n");

        if (!preview.folderIssues().isEmpty()) {
            builder.append("Folder notes:\n");
            for (ValidationIssue issue : preview.folderIssues()) {
                builder.append("- [").append(issue.severity()).append("] ")
                        .append(issue.code()).append(": ")
                        .append(issue.message()).append('\n');
            }
            builder.append('\n');
        }

        for (ParsedTimesheetFile file : preview.parsedFiles()) {
            builder.append(file.status()).append(" | ")
                    .append(file.sourcePath().getFileName()).append(" | ")
                    .append("entries=").append(file.entries().size()).append(" | ")
                    .append("total=").append(file.calculatedTotal());
            file.declaredTotal().ifPresent(total -> builder.append(" | declared=").append(total));
            builder.append('\n');

            int issueLimit = Math.min(5, file.issues().size());
            for (int i = 0; i < issueLimit; i++) {
                ValidationIssue issue = file.issues().get(i);
                builder.append("    - [").append(issue.severity()).append("] ")
                        .append(issue.code()).append(" at ")
                        .append(issue.field()).append(": ")
                        .append(issue.message()).append('\n');
            }
            if (file.issues().size() > issueLimit) {
                builder.append("    - ... ").append(file.issues().size() - issueLimit).append(" more issue(s)\n");
            }
        }

        return builder.toString();
    }

    private String formatDraftSaveResult(ImportDraftSaveResult result) {
        StringBuilder builder = new StringBuilder();
        builder.append("\nDraft saved.\n");
        builder.append("Batch ID: ").append(result.batchId()).append('\n');
        builder.append("Batch status: ").append(result.batchStatus()).append('\n');
        builder.append("Files checked: ").append(result.totalFiles()).append('\n');
        builder.append("Files staged: ").append(result.savedFiles()).append('\n');
        builder.append("Duplicate files skipped: ").append(result.skippedDuplicates()).append('\n');
        builder.append("Files blocked for review: ").append(result.blockedForReview()).append('\n');
        builder.append("Files failed: ").append(result.failedFiles()).append('\n');
        builder.append("Draft-ready entries: ").append(result.savedEntries()).append("\n\n");

        for (ImportDraftFileResult fileResult : result.fileResults()) {
            builder.append(fileResult.decision()).append(" | ")
                    .append(fileResult.parserStatus()).append(" | ")
                    .append(fileResult.sourcePath().getFileName()).append(" | entries=")
                    .append(fileResult.savedEntries()).append(" | ")
                    .append(fileResult.message()).append('\n');
        }

        return builder.toString();
    }

    private void showImportReview() {
        contentPanel.removeAll();
        contentPanel.add(new ImportReviewPanel(loadImportReviewUseCase, approveImportBatchUseCase, correctImportEntryUseCase), BorderLayout.CENTER);
        refreshContent();
    }

    private void showWeeklyTimesheet() {
        contentPanel.removeAll();
        contentPanel.add(new WeeklyTimesheetPanel(loadWeeklyTimesheetUseCase, saveWeeklyEntryUseCase), BorderLayout.CENTER);
        refreshContent();
    }

    private void showMonthlyCalendar() {
        contentPanel.removeAll();
        contentPanel.add(new MonthlyCalendarPanel(loadMonthlyCalendarUseCase), BorderLayout.CENTER);
        refreshContent();
    }

    private void showYearlyDashboard() {
        contentPanel.removeAll();
        contentPanel.add(new YearlyDashboardPanel(loadYearlyDashboardUseCase), BorderLayout.CENTER);
        refreshContent();
    }

    private void showPayrollReports() {
        contentPanel.removeAll();
        contentPanel.add(new PayrollReportPanel(loadPayrollReportUseCase, loadUserSettingsUseCase), BorderLayout.CENTER);
        refreshContent();
    }

    private void showProfiles() {
        contentPanel.removeAll();
        contentPanel.add(new ProfileManagementPanel(loadProfilesUseCase, saveProfileUseCase, deactivateProfileUseCase), BorderLayout.CENTER);
        refreshContent();
        reloadProfileBox();
    }

    private void showBusinessReports() {
        contentPanel.removeAll();
        contentPanel.add(new BusinessReportsPanel(loadBusinessReportUseCase), BorderLayout.CENTER);
        refreshContent();
    }

    private void showIncomeReport() {
        contentPanel.removeAll();
        contentPanel.add(new IncomeReportPanel(loadPayrollReportUseCase, loadUserSettingsUseCase), BorderLayout.CENTER);
        refreshContent();
    }

    private void showBillingDocuments() {
        contentPanel.removeAll();
        contentPanel.add(new BillingDocumentPanel(loadPayrollReportUseCase, loadUserSettingsUseCase, loadProfilesUseCase), BorderLayout.CENTER);
        refreshContent();
    }

    private void showAttachments() {
        contentPanel.removeAll();
        contentPanel.add(new AttachmentManagementPanel(loadAttachmentsUseCase, saveAttachmentUseCase, loadUserSettingsUseCase), BorderLayout.CENTER);
        refreshContent();
    }

    private void showRates() {
        contentPanel.removeAll();
        contentPanel.add(new RateManagementPanel(loadRatePeriodsUseCase, saveRatePeriodUseCase), BorderLayout.CENTER);
        refreshContent();
    }

    private void showCurrency() {
        contentPanel.removeAll();
        contentPanel.add(new CurrencyManagementPanel(loadCurrencyRatesUseCase, saveCurrencyRateUseCase), BorderLayout.CENTER);
        refreshContent();
    }

    private void showTags() {
        contentPanel.removeAll();
        contentPanel.add(new TagManagementPanel(loadWorkTagsUseCase, saveWorkTagUseCase, deactivateWorkTagUseCase), BorderLayout.CENTER);
        refreshContent();
    }

    private void showHolidays() {
        contentPanel.removeAll();
        contentPanel.add(new HolidayManagementPanel(loadHolidaysUseCase, saveHolidayUseCase, deactivateHolidayUseCase, applyHolidayToTimesheetUseCase), BorderLayout.CENTER);
        refreshContent();
    }

    private void showAuditLog() {
        contentPanel.removeAll();
        contentPanel.add(new AuditLogPanel(loadAuditLogsUseCase), BorderLayout.CENTER);
        refreshContent();
    }

    private void showBackupRestore() {
        contentPanel.removeAll();
        contentPanel.add(new BackupRestorePanel(backupDatabaseUseCase, restoreDatabaseBackupUseCase, loadUserSettingsUseCase), BorderLayout.CENTER);
        refreshContent();
    }


    private void showSystemHealth() {
        contentPanel.removeAll();
        contentPanel.add(new SystemHealthPanel(runSystemHealthCheckUseCase), BorderLayout.CENTER);
        refreshContent();
    }


    private void showSettings() {
        contentPanel.removeAll();
        contentPanel.add(new SettingsPanel(loadUserSettingsUseCase, saveUserSettingsUseCase, this::applySettingsFromPanel), BorderLayout.CENTER);
        refreshContent();
    }

    private void showPlaceholder(String screenName) {
        contentPanel.removeAll();

        JLabel label = new JLabel(
                "<html><h1>" + screenName + "</h1>" +
                        "<p>This screen is reserved in the enterprise architecture baseline.</p></html>"
        );
        label.setBorder(BorderFactory.createEmptyBorder(18, 18, 18, 18));

        contentPanel.add(label, BorderLayout.CENTER);
        refreshContent();
    }

    private void switchTheme() {
        AppTheme selectedTheme = themeSwitch.isSelected() ? AppTheme.DARK : AppTheme.LIGHT;
        applyTheme(selectedTheme, true);
    }

    private void applySettingsFromPanel(UserSettings settings) {
        AppTheme theme = AppTheme.fromName(settings.themeName());
        applyTheme(theme, false);
    }

    private void applyTheme(AppTheme selectedTheme, boolean persistPreference) {
        syncThemeSwitch(selectedTheme);
        ThemeManager.applyTheme(selectedTheme);
        SwingUtilities.updateComponentTreeUI(this);
        if (persistPreference) {
            savePreferredTheme(selectedTheme);
        }
    }

    private void savePreferredTheme(AppTheme selectedTheme) {
        try {
            UserSettings current = loadUserSettingsUseCase.execute();
            UserSettings updated = current.withTheme(selectedTheme.name());
            saveUserSettingsUseCase.execute(updated);
        } catch (Exception exception) {
            JOptionPane.showMessageDialog(this,
                    "Theme changed for this session, but the preference could not be saved: " + exception.getMessage(),
                    "Theme preference warning",
                    JOptionPane.WARNING_MESSAGE);
        }
    }

    private void refreshContent() {
        contentPanel.revalidate();
        contentPanel.repaint();
    }
}
