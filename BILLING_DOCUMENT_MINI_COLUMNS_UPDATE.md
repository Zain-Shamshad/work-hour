# Billing Document Mini / Column Update

Updated `BillingDocumentPanel` with:

- Month/year/week detail in generated document details.
- Optional mini invoice / compact proof layout.
- Cached checkboxes for Rate, Line Total, and Accumulated Total columns.
- Line Total and Accumulated Total cells show both hours and money.
- Payment Summary converted to a compact table with pay row and hours row.
- Currency / Conversion section added with source currency, display currency, conversion rate, source total, converted total, and example converted hourly rate.
- Removed the top computer-generated subtitle.
- From / To sections use equal-height card styling.
- Blank values are skipped without leaving extra empty lines.
- Existing HTML / PNG output, document number sequence, open report/directory prompt, and cache behavior remain intact.

Compile check performed with `javac` using local FlatLaf/SLF4J stubs.
