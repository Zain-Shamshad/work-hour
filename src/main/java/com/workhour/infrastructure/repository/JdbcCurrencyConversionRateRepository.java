package com.workhour.infrastructure.repository;

import com.workhour.application.repository.CurrencyConversionRateRepository;
import com.workhour.domain.payroll.CurrencyConversionRate;
import com.workhour.infrastructure.database.DatabaseManager;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Currency;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

public final class JdbcCurrencyConversionRateRepository implements CurrencyConversionRateRepository {
    private final DatabaseManager databaseManager;

    public JdbcCurrencyConversionRateRepository(DatabaseManager databaseManager) {
        this.databaseManager = Objects.requireNonNull(databaseManager, "databaseManager cannot be null");
        this.databaseManager.initializeSchema();
    }

    @Override
    public List<CurrencyConversionRate> findAll() {
        try (Connection connection = databaseManager.openConnection();
             PreparedStatement statement = connection.prepareStatement("""
                     SELECT id, from_currency, to_currency, conversion_rate, effective_from, notes
                     FROM currency_rates
                     WHERE active = TRUE
                     ORDER BY effective_from DESC, from_currency ASC, to_currency ASC, created_at DESC
                     """)) {
            try (ResultSet resultSet = statement.executeQuery()) {
                List<CurrencyConversionRate> rates = new ArrayList<>();
                while (resultSet.next()) {
                    rates.add(mapRate(resultSet));
                }
                return List.copyOf(rates);
            }
        } catch (SQLException exception) {
            throw new IllegalStateException("Unable to load currency conversion rates.", exception);
        }
    }

    @Override
    public Optional<CurrencyConversionRate> findApplicableRate(Currency fromCurrency, Currency toCurrency, LocalDate workDate) {
        Objects.requireNonNull(fromCurrency, "fromCurrency cannot be null");
        Objects.requireNonNull(toCurrency, "toCurrency cannot be null");
        Objects.requireNonNull(workDate, "workDate cannot be null");
        if (fromCurrency.equals(toCurrency)) {
            return Optional.of(new CurrencyConversionRate(UUID.nameUUIDFromBytes((fromCurrency.getCurrencyCode() + toCurrency.getCurrencyCode()).getBytes(StandardCharsets.UTF_8)), fromCurrency, toCurrency, BigDecimal.ONE, LocalDate.MIN, "Identity conversion"));
        }
        try (Connection connection = databaseManager.openConnection();
             PreparedStatement statement = connection.prepareStatement("""
                     SELECT id, from_currency, to_currency, conversion_rate, effective_from, notes
                     FROM currency_rates
                     WHERE active = TRUE
                       AND from_currency = ?
                       AND to_currency = ?
                       AND effective_from <= ?
                     ORDER BY effective_from DESC, created_at DESC
                     LIMIT 1
                     """)) {
            statement.setString(1, fromCurrency.getCurrencyCode());
            statement.setString(2, toCurrency.getCurrencyCode());
            statement.setDate(3, Date.valueOf(workDate));
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next() ? Optional.of(mapRate(resultSet)) : Optional.empty();
            }
        } catch (SQLException exception) {
            throw new IllegalStateException("Unable to find currency rate.", exception);
        }
    }

    @Override
    public void save(CurrencyConversionRate conversionRate) {
        Objects.requireNonNull(conversionRate, "conversionRate cannot be null");
        try (Connection connection = databaseManager.openConnection()) {
            boolean previousAutoCommit = connection.getAutoCommit();
            connection.setAutoCommit(false);
            try {
                if (exists(connection, conversionRate.id())) updateExisting(connection, conversionRate); else insertNew(connection, conversionRate);
                writeAuditLog(connection, conversionRate);
                connection.commit();
            } catch (Exception exception) {
                connection.rollback();
                throw exception;
            } finally {
                connection.setAutoCommit(previousAutoCommit);
            }
        } catch (SQLException exception) {
            throw new IllegalStateException("Unable to save currency conversion rate.", exception);
        }
    }

    @Override
    public void delete(UUID id) {
        Objects.requireNonNull(id, "id cannot be null");
        try (Connection connection = databaseManager.openConnection();
             PreparedStatement statement = connection.prepareStatement("UPDATE currency_rates SET active = FALSE, updated_at = CURRENT_TIMESTAMP WHERE id = ?")) {
            statement.setString(1, id.toString());
            statement.executeUpdate();
        } catch (SQLException exception) {
            throw new IllegalStateException("Unable to delete currency conversion rate " + id + ".", exception);
        }
    }

    private boolean exists(Connection connection, UUID id) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("SELECT COUNT(*) FROM currency_rates WHERE id = ?")) {
            statement.setString(1, id.toString());
            try (ResultSet resultSet = statement.executeQuery()) {
                resultSet.next();
                return resultSet.getInt(1) > 0;
            }
        }
    }

    private void insertNew(Connection connection, CurrencyConversionRate rate) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                INSERT INTO currency_rates (id, from_currency, to_currency, conversion_rate, effective_from, notes, active)
                VALUES (?, ?, ?, ?, ?, ?, TRUE)
                """)) {
            statement.setString(1, rate.id().toString());
            statement.setString(2, rate.fromCurrency().getCurrencyCode());
            statement.setString(3, rate.toCurrency().getCurrencyCode());
            statement.setBigDecimal(4, rate.conversionRate());
            statement.setDate(5, Date.valueOf(rate.effectiveFrom()));
            statement.setString(6, rate.notes());
            statement.executeUpdate();
        }
    }

    private void updateExisting(Connection connection, CurrencyConversionRate rate) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                UPDATE currency_rates
                SET from_currency = ?, to_currency = ?, conversion_rate = ?, effective_from = ?, notes = ?, active = TRUE, updated_at = CURRENT_TIMESTAMP
                WHERE id = ?
                """)) {
            statement.setString(1, rate.fromCurrency().getCurrencyCode());
            statement.setString(2, rate.toCurrency().getCurrencyCode());
            statement.setBigDecimal(3, rate.conversionRate());
            statement.setDate(4, Date.valueOf(rate.effectiveFrom()));
            statement.setString(5, rate.notes());
            statement.setString(6, rate.id().toString());
            statement.executeUpdate();
        }
    }

    private void writeAuditLog(Connection connection, CurrencyConversionRate rate) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                INSERT INTO audit_logs (id, event_type, event_summary, entity_type, entity_id)
                VALUES (?, ?, ?, ?, ?)
                """)) {
            statement.setString(1, UUID.randomUUID().toString());
            statement.setString(2, "CURRENCY_RATE_SAVED");
            statement.setString(3, "Saved conversion rate " + rate.fromCurrency().getCurrencyCode() + " -> " + rate.toCurrency().getCurrencyCode() + " = " + rate.conversionRate() + " effective " + rate.effectiveFrom() + ".");
            statement.setString(4, "currency_rates");
            statement.setString(5, rate.id().toString());
            statement.executeUpdate();
        }
    }

    private CurrencyConversionRate mapRate(ResultSet resultSet) throws SQLException {
        return new CurrencyConversionRate(
                UUID.fromString(resultSet.getString("id")),
                Currency.getInstance(resultSet.getString("from_currency")),
                Currency.getInstance(resultSet.getString("to_currency")),
                resultSet.getBigDecimal("conversion_rate"),
                resultSet.getDate("effective_from").toLocalDate(),
                resultSet.getString("notes")
        );
    }
}
