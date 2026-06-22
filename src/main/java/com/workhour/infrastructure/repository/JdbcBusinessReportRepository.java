package com.workhour.infrastructure.repository;

import com.workhour.application.repository.BusinessReportRepository;
import com.workhour.application.reporting.BusinessReport;
import com.workhour.application.reporting.BusinessReportRow;
import com.workhour.application.usecase.ExpectedHoursCalculator;
import com.workhour.domain.settings.UserSettings;
import com.workhour.domain.value.WorkDuration;
import com.workhour.infrastructure.database.DatabaseManager;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Currency;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

public final class JdbcBusinessReportRepository implements BusinessReportRepository {
    private final DatabaseManager databaseManager;

    public JdbcBusinessReportRepository(DatabaseManager databaseManager) {
        this.databaseManager = Objects.requireNonNull(databaseManager, "databaseManager cannot be null");
        this.databaseManager.initializeSchema();
    }

    @Override
    public BusinessReport loadCombinedReport(LocalDate startDate, LocalDate endDate, Currency displayCurrency) {
        try (Connection connection = databaseManager.openConnection()) {
            UserSettings settings = loadSettings(connection);
            ExpectedHoursCalculator calculator = new ExpectedHoursCalculator(settings);
            List<BusinessReportRow> rows = new ArrayList<>();
            int totalWorkedMinutes = 0;
            int totalExpectedMinutes = 0;
            BigDecimal calculatedPay = BigDecimal.ZERO;
            BigDecimal expectedPay = BigDecimal.ZERO;

            try (PreparedStatement profileStatement = connection.prepareStatement("""
                    SELECT id, display_name
                    FROM profiles
                    WHERE active = TRUE
                    ORDER BY LOWER(display_name)
                    """)) {
                try (ResultSet profileRs = profileStatement.executeQuery()) {
                    while (profileRs.next()) {
                        UUID profileId = UUID.fromString(profileRs.getString("id"));
                        String profileName = profileRs.getString("display_name");
                        int workedMinutes = workedMinutes(connection, profileId, startDate, endDate);
                        int entryCount = entryCount(connection, profileId, startDate, endDate);
                        WorkDuration worked = WorkDuration.ofMinutes(workedMinutes);
                        WorkDuration expected = calculator.expectedForRange(startDate, endDate);
                        BigDecimal profileCalculatedPay = calculatedPay(connection, profileId, startDate, endDate, displayCurrency, settings);
                        BigDecimal profileExpectedPay = expectedPay(connection, startDate, endDate, displayCurrency, settings);
                        String hoursVariance = calculator.varianceLabel(worked, expected);
                        String payVariance = payVarianceLabel(displayCurrency, profileCalculatedPay.subtract(profileExpectedPay));
                        rows.add(new BusinessReportRow(profileId, profileName, worked, expected, hoursVariance, profileCalculatedPay, profileExpectedPay, payVariance, displayCurrency, entryCount));
                        totalWorkedMinutes += workedMinutes;
                        totalExpectedMinutes += expected.totalMinutes();
                        calculatedPay = calculatedPay.add(profileCalculatedPay);
                        expectedPay = expectedPay.add(profileExpectedPay);
                    }
                }
            }
            WorkDuration workedTotal = WorkDuration.ofMinutes(totalWorkedMinutes);
            WorkDuration expectedTotal = WorkDuration.ofMinutes(totalExpectedMinutes);
            String hoursVariance = calculator.varianceLabel(workedTotal, expectedTotal);
            String payVariance = payVarianceLabel(displayCurrency, calculatedPay.subtract(expectedPay));
            return new BusinessReport(startDate, endDate, workedTotal, expectedTotal, hoursVariance, calculatedPay, expectedPay, payVariance, displayCurrency, rows);
        } catch (SQLException exception) {
            throw new IllegalStateException("Unable to load combined business report.", exception);
        }
    }

    private int workedMinutes(Connection connection, UUID profileId, LocalDate startDate, LocalDate endDate) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                SELECT COALESCE(SUM(duration_minutes), 0)
                FROM work_entries
                WHERE profile_id = ? AND active = TRUE AND work_date BETWEEN ? AND ?
                """)) {
            statement.setString(1, profileId.toString());
            statement.setDate(2, Date.valueOf(startDate));
            statement.setDate(3, Date.valueOf(endDate));
            try (ResultSet rs = statement.executeQuery()) { rs.next(); return rs.getInt(1); }
        }
    }

    private int entryCount(Connection connection, UUID profileId, LocalDate startDate, LocalDate endDate) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                SELECT COUNT(*)
                FROM work_entries
                WHERE profile_id = ? AND active = TRUE AND work_date BETWEEN ? AND ?
                """)) {
            statement.setString(1, profileId.toString());
            statement.setDate(2, Date.valueOf(startDate));
            statement.setDate(3, Date.valueOf(endDate));
            try (ResultSet rs = statement.executeQuery()) { rs.next(); return rs.getInt(1); }
        }
    }

    private BigDecimal calculatedPay(Connection connection, UUID profileId, LocalDate startDate, LocalDate endDate, Currency displayCurrency, UserSettings settings) throws SQLException {
        BigDecimal total = BigDecimal.ZERO;
        try (PreparedStatement statement = connection.prepareStatement("""
                SELECT work_date, duration_minutes
                FROM work_entries
                WHERE profile_id = ? AND active = TRUE AND work_date BETWEEN ? AND ?
                ORDER BY work_date
                """)) {
            statement.setString(1, profileId.toString());
            statement.setDate(2, Date.valueOf(startDate));
            statement.setDate(3, Date.valueOf(endDate));
            try (ResultSet rs = statement.executeQuery()) {
                while (rs.next()) {
                    total = total.add(amountForDate(connection, rs.getDate("work_date").toLocalDate(), rs.getInt("duration_minutes"), displayCurrency, settings));
                }
            }
        }
        return total.setScale(scale(displayCurrency, settings), rounding(settings));
    }

    private BigDecimal expectedPay(Connection connection, LocalDate startDate, LocalDate endDate, Currency displayCurrency, UserSettings settings) throws SQLException {
        BigDecimal total = BigDecimal.ZERO;
        for (LocalDate date = startDate; !date.isAfter(endDate); date = date.plusDays(1)) {
            if (isWeekend(date)) {
                continue;
            }
            total = total.add(amountForDate(connection, date, settings.expectedWorkMinutesPerDay(), displayCurrency, settings));
        }
        return total.setScale(scale(displayCurrency, settings), rounding(settings));
    }

    private BigDecimal amountForDate(Connection connection, LocalDate date, int minutes, Currency displayCurrency, UserSettings settings) throws SQLException {
        Rate rate = rateForDate(connection, date);
        if (rate == null || minutes == 0) {
            return BigDecimal.ZERO.setScale(scale(displayCurrency, settings), rounding(settings));
        }
        BigDecimal hours = BigDecimal.valueOf(minutes).divide(BigDecimal.valueOf(60), 8, rounding(settings));
        BigDecimal source = rate.hourlyRate.multiply(hours);
        if (rate.currency.equals(displayCurrency)) {
            return source.setScale(scale(displayCurrency, settings), rounding(settings));
        }
        BigDecimal conversion = conversionRate(connection, rate.currency, displayCurrency, date);
        if (conversion == null) {
            return BigDecimal.ZERO.setScale(scale(displayCurrency, settings), rounding(settings));
        }
        return source.multiply(conversion).setScale(scale(displayCurrency, settings), rounding(settings));
    }

    private Rate rateForDate(Connection connection, LocalDate date) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                SELECT hourly_rate, currency_code
                FROM rate_periods
                WHERE active = TRUE AND effective_from <= ? AND (effective_to IS NULL OR effective_to >= ?)
                ORDER BY effective_from DESC
                LIMIT 1
                """)) {
            statement.setDate(1, Date.valueOf(date));
            statement.setDate(2, Date.valueOf(date));
            try (ResultSet rs = statement.executeQuery()) {
                if (!rs.next()) return null;
                return new Rate(rs.getBigDecimal("hourly_rate"), Currency.getInstance(rs.getString("currency_code")));
            }
        }
    }

    private BigDecimal conversionRate(Connection connection, Currency from, Currency to, LocalDate date) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                SELECT conversion_rate
                FROM currency_rates
                WHERE active = TRUE AND from_currency = ? AND to_currency = ? AND effective_from <= ?
                ORDER BY effective_from DESC
                LIMIT 1
                """)) {
            statement.setString(1, from.getCurrencyCode());
            statement.setString(2, to.getCurrencyCode());
            statement.setDate(3, Date.valueOf(date));
            try (ResultSet rs = statement.executeQuery()) {
                return rs.next() ? rs.getBigDecimal("conversion_rate") : null;
            }
        }
    }

    private UserSettings loadSettings(Connection connection) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                SELECT base_currency, display_currency, money_scale, rate_scale, rounding_mode, week_start_day, backup_folder,
                       auto_backup_before_restore, theme_name, expected_work_minutes_per_day, current_profile_id
                FROM settings WHERE id = 'default' LIMIT 1
                """)) {
            try (ResultSet rs = statement.executeQuery()) {
                if (!rs.next()) return UserSettings.defaults();
                return new UserSettings(Currency.getInstance(rs.getString("base_currency")), Currency.getInstance(rs.getString("display_currency")),
                        rs.getInt("money_scale"), rs.getInt("rate_scale"), rs.getString("rounding_mode"), DayOfWeek.valueOf(rs.getString("week_start_day")),
                        java.nio.file.Path.of(rs.getString("backup_folder")), rs.getBoolean("auto_backup_before_restore"),
                        rs.getString("theme_name"), rs.getInt("expected_work_minutes_per_day"), UUID.fromString(rs.getString("current_profile_id")));
            }
        }
    }

    private boolean isWeekend(LocalDate date) { return date.getDayOfWeek() == DayOfWeek.SATURDAY || date.getDayOfWeek() == DayOfWeek.SUNDAY; }
    private RoundingMode rounding(UserSettings settings) { return RoundingMode.valueOf(settings.roundingModeName()); }
    private int scale(Currency currency, UserSettings settings) { return Math.max(settings.moneyScale(), currency.getDefaultFractionDigits()); }
    private String payVarianceLabel(Currency currency, BigDecimal diff) { return diff.signum() == 0 ? "On target " + currency.getCurrencyCode() + " 0" : (diff.signum() > 0 ? "Over " : "Less ") + currency.getCurrencyCode() + " " + diff.abs().toPlainString(); }
    private record Rate(BigDecimal hourlyRate, Currency currency) { }
}
