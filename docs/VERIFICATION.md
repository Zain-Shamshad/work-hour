# WorkHour Verification Guide

Use this checklist after pulling an updated WorkHour ZIP into IntelliJ.

## 1. Maven checks

```bash
mvn clean test
mvn exec:java
```

Expected result:

- All tests pass.
- The Swing app opens.
- The database folder is created under `<user-home>/.workhour`.

## 2. System Health

Open `System Health` from the sidebar or press `Ctrl+H`.

Expected result:

- Java runtime is `PASS`.
- Database connection is `PASS`.
- Database schema is `PASS`.
- Default settings is `PASS`.
- Default tags is `PASS`.
- Backup folder is `PASS`.

Warnings about missing payroll rate coverage are normal before rates are configured.

## 3. Backup before import

Open `Backup / Restore` and create a backup before importing real files.

Expected result:

- A `.sql` backup file is created in the configured backup folder.
- An audit log row is created.

## 4. Import preview

Open `Folder Import`, choose the root `Hours` folder, and click `Preview Import`.

Expected result:

- Text files are scanned.
- Receipt/image files are skipped.
- Files with mismatched totals are marked `NEEDS_REVIEW`.
- No final `work_entries` rows are created yet.

## 5. Save draft and review

Click `Save Draft`, then open `Import Review`.

Expected result:

- Safe files are staged as draft-ready.
- Blocked files remain reviewable.
- Manual corrections can be applied to blocked entries.
- Approval writes only draft-ready rows to final `work_entries`.

## 6. Configure payroll data

Open `Rates` and add at least one effective-date hourly rate.

Optional: open `Currency` and add a conversion rate if display currency differs from the rate currency.

Expected result:

- Payroll reports show row-level explanations.
- Missing rate or missing currency conversion appears as a validation issue instead of a guessed calculation.

## 7. Export reports

Open Weekly, Monthly, Yearly, and Payroll screens.

Expected result:

- CSV export succeeds.
- Printable text report succeeds.

## 8. Re-run System Health

Run `System Health` again before using exported payroll totals.

Expected result:

- No `FAIL` rows.
- Any `WARNING` rows are understood and acceptable before export.
