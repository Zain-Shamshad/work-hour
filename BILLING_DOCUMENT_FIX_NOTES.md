# WorkHour Billing Document Fix

Updated classes:

- `src/main/java/com/workhour/ui/billing/BillingDocumentPanel.java`
- `src/main/java/com/workhour/application/usecase/LoadPayrollReportUseCase.java`
- `src/main/java/com/workhour/application/usecase/ExpectedHoursCalculator.java`
- `src/main/java/com/workhour/ui/MainFrame.java`

Highlights:

- Cached billing form state using Java Preferences.
- New invoice document number pattern: `IN-yyMMdd-n`, for example `IN-260623-1`.
- Receipt document number pattern: `RC-yyMMdd-n`.
- Period combo now updates dates.
- Added Previous / Next navigation for week, month, and custom ranges.
- Added HTML / PNG output option with cached state.
- After generating, user can open report, open directory, or close.
- Revised invoice layout: `HOURS INVOICE`, daily rows, total row, accumulated total, bottom-right printed timestamp.
- Optional signature line.
- Optional notes and terms; blank sections are not printed.
- Optional receiving bank section with individual print checkboxes.
- From / To print-detail checkboxes.
- Profile-level expected work minutes are now used in payroll expected hours/pay calculations when a profile is active.
