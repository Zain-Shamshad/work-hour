# WorkHour

Enterprise-grade Java 17 Swing desktop application baseline for work-hour tracking, cumulative weekly text-file import, manual import correction, import review, and payroll-grade future reporting.

## Root package

```text
com.workhour
```

## Current milestones completed

1. Java 17 Maven baseline.
2. FlatLaf light/dark theme switching.
3. Clean package structure for UI, application, domain, infrastructure, and reporting expansion.
4. Robust parser for the existing `Hours` folder files without requiring file-format changes.
5. Folder Import preview screen using `SwingWorker`.
6. H2 local database draft storage.
7. Import Review screen.
8. Manual correction workflow for blocked draft entries.
9. Approval flow from safe draft entries into final `work_entries`.

## Important import behavior

The actual source files use this pattern:

```text
Tuesday : 05:10 > 11:10
```

WorkHour treats this as:

```text
05:10 = daily duration
11:10 = cumulative weekly total
```

The parser keeps the raw line and normalized values.

## Safe import workflow

```text
Folder Import -> Preview Import -> Save Draft -> Import Review -> Correct Blocked Entries -> Approve Safe Entries
```

No uncertain record is silently posted to final work entries.

### Draft save rules

- `SUCCESS` and `WARNING` files are staged as `DRAFT_READY`.
- `NEEDS_REVIEW` and `FAILED` files are stored as `REVIEW_BLOCKED`.
- Exact duplicate source files are skipped using normalized source path hash + file content hash.

### Manual correction rules

- Select a draft entry in Import Review and click `Correct Selected Entry`.
- You can correct work date, day type, daily duration, optional cumulative total, tags, notes, and raw imported line.
- Approved or skipped entries cannot be changed through import correction.
- A corrected entry becomes `DRAFT_READY`.
- If a file has no remaining `REVIEW_BLOCKED` entries, its draft decision becomes `SAVED_TO_DRAFT`.
- Every correction is written to `audit_logs` and also records a `MANUAL_CORRECTION_APPLIED` validation issue.
- The correction update runs inside a transaction, so partial changes are rolled back on failure.

### Approval rules

- Only `DRAFT_READY` entries are approved into final `work_entries`.
- Existing `work_date` conflicts are marked `SKIPPED_EXISTING` and are not overwritten.
- `REVIEW_BLOCKED` entries remain blocked until manually corrected.
- Approval runs inside a transaction, so partial approval is not committed on failure.

## Database location

Default H2 file database:

```text
<user-home>/.workhour/workhour.mv.db
```

## Run

```bash
mvn clean test
mvn exec:java
```

## Main classes added in this milestone

```text
com.workhour.ui.imports.ImportReviewPanel
com.workhour.application.usecase.CorrectImportEntryUseCase
com.workhour.application.usecase.LoadImportReviewUseCase
com.workhour.application.usecase.ApproveImportBatchUseCase
com.workhour.application.repository.ImportReviewRepository
com.workhour.infrastructure.repository.JdbcImportReviewRepository
com.workhour.domain.importing.ImportEntryCorrectionCommand
com.workhour.domain.importing.ImportEntryCorrectionResult
com.workhour.domain.importing.ImportBatchSummary
com.workhour.domain.importing.ImportFileReviewRow
com.workhour.domain.importing.ImportWorkEntryDraft
com.workhour.domain.importing.ImportApprovalResult
com.workhour.domain.importing.ImportWorkEntryStatus
```

## Next recommended phase

Build the final conflict-resolution choices before approval:

1. Skip existing record.
2. Replace existing record.
3. Merge tags with existing record.
4. Keep both as separate version/manual adjustment.
5. Recalculate weekly totals after corrections.

## Phase update: import conflict resolution

The Import Review screen now has a conflict strategy selector before approving draft-ready entries.

Supported strategies:

- **Skip existing**: leaves existing final entries unchanged and marks conflicting draft entries as skipped.
- **Replace existing**: overwrites the existing final entry for the same work date with the imported entry.
- **Merge tags**: keeps the existing final duration/day type and merges imported tags/notes into the existing entry.
- **Keep both as version**: stores the imported row as another version for the same work date.
- **Ask user later**: leaves conflicting entries draft-ready and writes a validation issue so they can be handled later.

The default remains **Skip existing** because it is the safest behavior for payroll-grade data.

Schema note: `work_entries` now supports versioned rows for the same `work_date` using `entry_version`, `source_import_entry_id`, and `import_conflict_strategy`. This allows the app to keep both values during import conflicts instead of forcing overwrite.

## Phase update: Weekly Timesheet screen

The `Weekly Timesheet` sidebar item now opens a real Monday-to-Sunday editor backed by final approved `work_entries`.

Added classes:

```text
com.workhour.ui.timesheet.WeeklyTimesheetPanel
com.workhour.application.usecase.LoadWeeklyTimesheetUseCase
com.workhour.application.usecase.SaveWeeklyEntryUseCase
com.workhour.application.timesheet.WeeklyTimesheet
com.workhour.application.timesheet.WeeklyTimesheetRow
com.workhour.application.timesheet.WeeklyTimesheetSummary
com.workhour.application.timesheet.SaveWeeklyEntryCommand
com.workhour.application.timesheet.SaveWeeklyEntryResult
com.workhour.infrastructure.repository.JdbcWorkEntryRepository
```

The screen supports:

- Previous Week / This Week / Next Week navigation.
- Monday-to-Sunday rows.
- Existing approved imported entries loaded from H2.
- Blank rows for missing dates.
- Editable day type, duration, tags, and notes.
- Duration values above 24 hours, for example `29:40`, `35:15`, or `120:00`.
- Validation before saving.
- Weekend-off rows with hours are blocked.
- Weekend normal-work rows with hours are saved with a warning so payroll rules can later be corrected.
- Saves are written through the application use case and JDBC repository, not directly from Swing.
- Every weekly editor save writes an `audit_logs` record.

This is intentionally still a work-entry screen, not a payroll calculation screen. Payroll/rate/currency calculations should stay in the later payroll phase.

## Phase update: Monthly Calendar screen

The `Monthly Calendar` sidebar item now opens a real visual calendar backed by final approved `work_entries`.

Added classes:

```text
com.workhour.ui.calendar.MonthlyCalendarPanel
com.workhour.application.usecase.LoadMonthlyCalendarUseCase
com.workhour.application.calendar.MonthlyCalendar
com.workhour.application.calendar.MonthlyCalendarDay
com.workhour.application.calendar.MonthlyCalendarSummary
```

The screen supports:

- Previous Month / This Month / Next Month navigation.
- Monday-to-Sunday visual calendar layout.
- Daily duration display.
- Weekend detection.
- Weekend-work visibility.
- Paid leave visibility.
- Missing weekday detection.
- Review warnings for unusual calendar cases.
- Monthly totals for weekday hours, weekend hours, and paid leave hours.
- Day details panel with date, day type, duration, tags, notes, and entry id.

The monthly calendar is read-only for this phase. Editing remains centralized in the Weekly Timesheet screen so validation and audit logging stay consistent.

## Next recommended phase

Build the Yearly Dashboard screen with totals by month, paid/unpaid hours, weekend work count, leave counts, and highest/lowest month summaries.

## Phase update: Yearly Dashboard screen

The `Yearly Dashboard` sidebar item now opens a real dashboard backed by final approved `work_entries`.

Added classes:

```text
com.workhour.ui.yearly.YearlyDashboardPanel
com.workhour.application.usecase.LoadYearlyDashboardUseCase
com.workhour.application.yearly.YearlyDashboard
com.workhour.application.yearly.YearlyDashboardSummary
com.workhour.application.yearly.YearlyMonthSummary
```

The screen supports:

- Previous Year / This Year / Next Year navigation.
- Year-level summary cards.
- Month-by-month totals table.
- Total hours.
- Paid hours.
- Unpaid hours.
- Average weekly hours.
- Highest month by total hours.
- Lowest non-zero month by total hours.
- Missing weekday count.
- Holiday count.
- Weekend worked count.
- Special leave count.
- Review warning count.

The yearly dashboard is read-only for this phase. Editing still happens through the Weekly Timesheet screen, while import safety remains controlled through Folder Import and Import Review.

## Next recommended phase

Build the payroll/rate/currency calculation layer:

1. Rate plans and rate periods.
2. Correct rate lookup by effective date.
3. Weekend and holiday pay rules.
4. BigDecimal earnings calculation.
5. Currency conversion rates by effective date.
6. Payroll breakdown report for a selected date range.

## Phase update: Payroll, rates, and currency

The `Payroll Reports`, `Rates`, and `Currency` sidebar items now open real screens.

Added classes:

```text
com.workhour.domain.payroll.RatePeriod
com.workhour.domain.payroll.CurrencyConversionRate
com.workhour.domain.payroll.PayCategory
com.workhour.domain.payroll.PayrollDayCalculation
com.workhour.domain.payroll.PayrollReport
com.workhour.domain.payroll.PayrollReportSummary
com.workhour.application.usecase.LoadPayrollReportUseCase
com.workhour.application.usecase.LoadRatePeriodsUseCase
com.workhour.application.usecase.SaveRatePeriodUseCase
com.workhour.application.usecase.LoadCurrencyRatesUseCase
com.workhour.application.usecase.SaveCurrencyRateUseCase
com.workhour.infrastructure.repository.JdbcRatePeriodRepository
com.workhour.infrastructure.repository.JdbcCurrencyConversionRateRepository
com.workhour.ui.payroll.PayrollReportPanel
com.workhour.ui.payroll.RateManagementPanel
com.workhour.ui.payroll.CurrencyManagementPanel
```

Payroll calculations use `BigDecimal`, effective-date rates, effective-date currency conversion, and row-level explanations.

## Phase update: Tag and Holiday Management

The `Tags` and `Holidays` sidebar items now open real configuration screens.

Added classes:

```text
com.workhour.domain.configuration.WorkTag
com.workhour.domain.configuration.Holiday
com.workhour.application.repository.WorkTagRepository
com.workhour.application.repository.HolidayRepository
com.workhour.application.usecase.LoadWorkTagsUseCase
com.workhour.application.usecase.SaveWorkTagUseCase
com.workhour.application.usecase.DeactivateWorkTagUseCase
com.workhour.application.usecase.LoadHolidaysUseCase
com.workhour.application.usecase.SaveHolidayUseCase
com.workhour.application.usecase.DeactivateHolidayUseCase
com.workhour.application.usecase.ApplyHolidayToTimesheetUseCase
com.workhour.infrastructure.repository.JdbcWorkTagRepository
com.workhour.infrastructure.repository.JdbcHolidayRepository
com.workhour.ui.configuration.TagManagementPanel
com.workhour.ui.configuration.HolidayManagementPanel
```

The database now includes:

```text
work_tags
holidays
```

Default tags are seeded automatically:

- Paid Holiday
- Fatherhood Leave
- Gift Leave
- Sick Leave
- Weekend Work
- Double Pay
- Manual Adjustment
- Overtime

Tag management supports:

- Tag name.
- Default day type.
- Paid/unpaid default behavior.
- Payroll multiplier.
- Color marker.
- Notes.
- Deactivation without deleting historical text tags from existing entries.

Holiday management supports:

- Paid holidays.
- Unpaid holidays.
- Fatherhood leave.
- Gift leave.
- Sick leave.
- Weekend exceptions.
- Custom notes and tags.
- Applying a configured holiday directly into final `work_entries` as a new versioned timesheet entry.

Payroll reports now accept managed tag multipliers. For example, a configured `Double Pay` tag can apply a `2.00` multiplier while still keeping the old fallback behavior for imported/manual tag text.

## Next recommended phase

Build the Audit Log screen and Backup / Restore screen:

1. Show audit records chronologically.
2. Filter by entity type and event type.
3. Export audit log as CSV.
4. Create full database backup.
5. Restore database backup with confirmation and safety checks.

## Phase update: Audit Log + Backup / Restore

The `Audit Log` sidebar item now opens a searchable traceability screen backed by the `audit_logs` table.

Added classes:

```text
com.workhour.domain.audit.AuditLogEntry
com.workhour.domain.audit.AuditLogFilter
com.workhour.application.repository.AuditLogRepository
com.workhour.application.usecase.LoadAuditLogsUseCase
com.workhour.infrastructure.repository.JdbcAuditLogRepository
com.workhour.ui.audit.AuditLogPanel
```

Audit Log screen supports:

- Search by event type, summary, entity type, or entity id.
- Filter by event type.
- Filter by date range.
- Limit result count to keep the UI fast.
- Sortable Swing table.
- CSV export of the currently loaded audit rows.

The `Backup / Restore` sidebar item now opens a database recovery screen.

Added classes:

```text
com.workhour.domain.backup.DatabaseBackupResult
com.workhour.domain.backup.DatabaseRestoreResult
com.workhour.application.repository.DatabaseBackupRepository
com.workhour.application.usecase.BackupDatabaseUseCase
com.workhour.application.usecase.RestoreDatabaseBackupUseCase
com.workhour.infrastructure.backup.H2DatabaseBackupRepository
com.workhour.ui.backup.BackupRestorePanel
```

Backup / Restore screen supports:

- Portable H2 SQL backups using `SCRIPT TO`.
- SQL restore using `DROP ALL OBJECTS` + `RUNSCRIPT FROM`.
- Confirmation before restore.
- Automatic pre-restore safety backup before the current database is replaced.
- Backup and restore events written to `audit_logs`.
- Default backup folder under `<user-home>/.workhour/backups`.

Use backups before large imports, manual correction sessions, rate/currency changes, holiday changes, or before testing restore behavior.

## Next recommended phase

Build export/report polish:

1. CSV export for weekly/monthly/yearly/payroll views.
2. Printable report layouts.
3. Settings screen for rounding, default currency, default week start, and backup folder.
4. Installer/runtime packaging for Windows.

## Phase update: Export / Report polish + Settings

The main reporting screens now include first-pass export controls so WorkHour data can leave the app without manual copying.

Added shared UI export helpers:

```text
com.workhour.ui.export.CsvExportSupport
com.workhour.ui.export.ReportExportSupport
```

Updated screens:

- Weekly Timesheet
  - `Export CSV`
  - `Printable Report`
- Monthly Calendar
  - `Export CSV`
  - `Printable Report`
- Yearly Dashboard
  - `Export CSV`
  - `Printable Report`
- Payroll Reports
  - `Export CSV`
  - `Printable Report`

The printable reports are UTF-8 `.txt` files for this phase. They are deliberately simple and portable so they can be printed, copied into an email, or attached to payroll documentation. Later versions can add formal PDF output.

Added settings model and database-backed settings screen:

```text
com.workhour.domain.settings.UserSettings
com.workhour.application.repository.UserSettingsRepository
com.workhour.application.usecase.LoadUserSettingsUseCase
com.workhour.application.usecase.SaveUserSettingsUseCase
com.workhour.infrastructure.repository.JdbcUserSettingsRepository
com.workhour.ui.settings.SettingsPanel
```

New database table:

```text
settings
```

Settings currently store:

- Base currency
- Display currency
- Money scale
- Rounding mode
- Week start day
- Backup folder
- Auto-backup-before-restore preference
- Preferred theme name

Saving settings writes an audit log entry. Existing payroll calculations still show the exact rate, multiplier, and conversion used per day; these settings provide defaults and policy configuration for the next reporting refinements.

## Next recommended phase

Build Windows packaging and UI polish:

1. Add `jpackage` build notes for Windows.
2. Add app icon/resource folder.
3. Add keyboard shortcuts to export/report actions.
4. Add settings-aware defaults to payroll report filters.
5. Add PDF report generation once the text/CSV report structure is stable.

## Phase update: Windows packaging + UI polish

This milestone adds installer/build readiness and a first pass of desktop usability polish.

Added runtime resources:

```text
src/main/resources/icons/workhour.png
src/main/resources/icons/workhour.ico
src/main/resources/simplelogger.properties
```

Added UI utility classes:

```text
com.workhour.ui.util.AppIconFactory
com.workhour.ui.shortcut.KeyboardShortcutInstaller
```

Updated theme handling:

- The preferred theme is loaded from the database-backed Settings record on startup.
- The top-right Light/Dark switch now saves the preferred theme back into Settings.
- Saving Settings applies the selected theme immediately.
- Invalid theme names safely fall back to `LIGHT`.

Added keyboard navigation:

```text
Ctrl+1  Dashboard
Ctrl+2  Weekly Timesheet
Ctrl+3  Monthly Calendar
Ctrl+4  Yearly Dashboard
Ctrl+5  Payroll Reports
Ctrl+I  Folder Import
Ctrl+R  Import Review
Ctrl+B  Backup / Restore
Ctrl+,  Settings
Ctrl+L  Toggle theme
Ctrl+H  System health
Ctrl+/  Keyboard shortcuts
```

Added a menu bar:

- File
  - Dashboard
  - Backup / Restore
  - Settings
  - Exit
- View
  - Weekly Timesheet
  - Monthly Calendar
  - Yearly Dashboard
  - Payroll Reports
  - Folder Import
  - Import Review
  - Toggle Light/Dark Theme
- Help
  - System Health
  - Keyboard Shortcuts

Settings-aware defaults now include:

- Payroll Reports load the saved display currency from Settings.
- Payroll calculation uses the saved money scale and rounding mode.
- Backup / Restore uses the saved backup folder as its default destination.

Packaging support added:

```text
scripts/run-dev.bat
scripts/build-runnable-jar.bat
scripts/package-windows.bat
scripts/package-windows.ps1
scripts/package-linux.sh
packaging/JPACKAGE.md
```

Maven package now creates a runnable dependency-included JAR:

```bash
mvn clean package
java -jar target/WorkHour.jar
```

Windows installer packaging:

```bat
scripts\package-windows.bat
```

The generated installer/app output is written under:

```text
dist
```

The project package remains:

```text
com.workhour
```

## Next recommended phase

Add final production hardening:

1. More integration tests for JDBC repositories and payroll settings.
2. Rich PDF report generation once the text/CSV report format is accepted.
3. Data migration/version table for future schema upgrades.
4. Optional encrypted backup support.
5. More precise role/policy separation if the app becomes multi-user later.

## Phase update: Final hardening + System Health

This milestone adds a practical diagnostics layer so the user can verify that the desktop app is ready before importing, approving, or calculating payroll data.

Added classes:

```text
com.workhour.domain.diagnostics.HealthCheckStatus
com.workhour.domain.diagnostics.HealthCheckResult
com.workhour.domain.diagnostics.SystemHealthReport
com.workhour.application.repository.SystemHealthRepository
com.workhour.application.usecase.RunSystemHealthCheckUseCase
com.workhour.infrastructure.repository.JdbcSystemHealthRepository
com.workhour.ui.diagnostics.SystemHealthPanel
```

The new `System Health` sidebar item and Help menu item run checks for:

- Java runtime version.
- H2 database connection.
- Required schema tables.
- Default settings row.
- Default/active work tags.
- Negative work-entry durations.
- Duplicate active work-date versions.
- Payroll rate coverage for active positive-duration entries.
- Configured backup folder existence and write access.

The screen supports:

- One-click health check rerun.
- Sortable results table.
- Pass / Warning / Fail summary.
- Recommended action per issue.
- CSV export of the diagnostic report.
- `Ctrl+H` shortcut.

Added tests:

```text
com.workhour.domain.diagnostics.SystemHealthReportTest
com.workhour.application.usecase.RunSystemHealthCheckUseCaseTest
com.workhour.infrastructure.repository.JdbcSystemHealthRepositoryTest
```

This is not a replacement for backups or review workflows. It is a pre-flight safety tool to detect obvious setup and data-integrity problems before payroll reports are exported.

## Recommended verification before real use

Run these in IntelliJ or terminal:

```bash
mvn clean test
mvn exec:java
```

Then in the app:

1. Open `System Health` and confirm there are no `FAIL` rows.
2. Open `Backup / Restore` and create a backup before your first full import.
3. Import the `Hours` folder using `Folder Import`.
4. Save the import as a draft.
5. Review/correct blocked entries in `Import Review`.
6. Approve safe entries.
7. Add a rate in `Rates` before running payroll reports.
8. Run `System Health` again before exporting payroll reports.

## Profiles, Expected Hours, Dashboard and Business Reports

This build adds profile-aware tracking and expected-hours/pay comparisons.

### Profiles

Use **Profiles** to add multiple people. The top bar profile selector switches the active profile quickly. Final `work_entries` are now scoped by the active profile, and import approval writes approved entries to the active profile.

### Expected hours

Use **Settings** to set **Expected hours per work day**. WorkHour calculates expected hours for weekdays and uses this to show:

- Total Hours Worked
- Total Hours Expected
- Over / Less hours

The calculations are shown in the weekly, monthly, yearly, payroll, dashboard, and business report screens.

### Expected pay

Payroll reports now show calculated pay, expected pay, and pay over/less. Expected pay is based on configured expected working time, effective-date hourly rates, currency conversion, display currency, and saved rounding settings.

### Business reports

Use **Business Reports** for combined reporting across all active profiles. The screen supports hours-based and money-based views from a business point of view.

### Table width and padding

Most app tables now use `com.workhour.ui.table.TableSupport`, which auto-adjusts column widths to visible content and applies consistent padding/row height.

## Latest update: dashboard, profiles, billing, attachments, income reports

This update adds a richer dashboard and several business-facing features requested after the profile/expected-hours phase.

### Dashboard

- Dashboard now contains at least three clear sections:
  - Current Profile Summary with 8 cards.
  - Calendar Explorer for current month.
  - Graphical Performance View with worked-vs-expected bars.
  - Quick Actions for today's entry status, weekly timesheet, monthly calendar, and payroll.
  - Performance Awareness notes.
- Today's quick action detects whether today is a configured work day and whether hours are already added.
- Weekend days are handled as non-expected days unless the user manually adds an exception/work entry.

### Profile-wise expected hours and employee details

- Profiles now have their own expected hours per work day.
- Settings keeps a global fallback, but the active profile's expected hours are used for weekly, monthly, yearly, dashboard, payroll, and income reports.
- Profile fields now include role, areas of expertise, skill sets, profile picture path, age, gender, employee code, work/personal email, work/personal contact, LinkedIn/social link, temporary/permanent address, additional details, and notes.
- Profiles screen can generate a printable employee card and a printable profile report using lightweight HTML output.

### Billing, receipts, attachments, and income reporting

- Billing Documents screen generates professional weekly/monthly/custom invoices to employers and receipts from the employer point of view.
- Attachments screen lets the user attach invoices, receipts, tax filing documents, salary proof, contracts, or other files to weekly/monthly/yearly/custom records.
- Income / Lost-Earned Report shows calculated income, expected income, and money lost or extra earned from hours below/above expected.

### Theme and formatting

- Dark theme is now the default seed and fallback.
- Settings theme still persists and is loaded on startup.
- Settings now includes Rate decimals so payroll rate display can be limited separately from money amount decimals.
