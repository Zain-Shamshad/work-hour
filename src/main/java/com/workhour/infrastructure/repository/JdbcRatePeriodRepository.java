package com.workhour.infrastructure.repository;

import com.workhour.application.repository.RatePeriodRepository;
import com.workhour.domain.payroll.RatePeriod;
import com.workhour.infrastructure.database.DatabaseManager;

import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Currency;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

public final class JdbcRatePeriodRepository implements RatePeriodRepository {
    private final DatabaseManager databaseManager;

    public JdbcRatePeriodRepository(DatabaseManager databaseManager) {
        this.databaseManager = Objects.requireNonNull(databaseManager, "databaseManager cannot be null");
        this.databaseManager.initializeSchema();
    }

    @Override
    public List<RatePeriod> findAll() {
        try (Connection connection = databaseManager.openConnection();
             PreparedStatement statement = connection.prepareStatement("""
                     SELECT id, effective_from, effective_to, hourly_rate, currency_code, notes
                     FROM rate_periods
                     WHERE active = TRUE
                     ORDER BY effective_from DESC, created_at DESC
                     """)) {
            try (ResultSet resultSet = statement.executeQuery()) {
                List<RatePeriod> periods = new ArrayList<>();
                while (resultSet.next()) {
                    periods.add(mapRatePeriod(resultSet));
                }
                return List.copyOf(periods);
            }
        } catch (SQLException exception) {
            throw new IllegalStateException("Unable to load rate periods.", exception);
        }
    }

    @Override
    public Optional<RatePeriod> findApplicableRate(java.time.LocalDate workDate) {
        Objects.requireNonNull(workDate, "workDate cannot be null");
        try (Connection connection = databaseManager.openConnection();
             PreparedStatement statement = connection.prepareStatement("""
                     SELECT id, effective_from, effective_to, hourly_rate, currency_code, notes
                     FROM rate_periods
                     WHERE active = TRUE
                       AND effective_from <= ?
                       AND (effective_to IS NULL OR effective_to >= ?)
                     ORDER BY effective_from DESC, created_at DESC
                     LIMIT 1
                     """)) {
            statement.setDate(1, Date.valueOf(workDate));
            statement.setDate(2, Date.valueOf(workDate));
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next() ? Optional.of(mapRatePeriod(resultSet)) : Optional.empty();
            }
        } catch (SQLException exception) {
            throw new IllegalStateException("Unable to find rate period for " + workDate + ".", exception);
        }
    }

    @Override
    public void save(RatePeriod ratePeriod) {
        Objects.requireNonNull(ratePeriod, "ratePeriod cannot be null");
        try (Connection connection = databaseManager.openConnection()) {
            boolean previousAutoCommit = connection.getAutoCommit();
            connection.setAutoCommit(false);
            try {
                if (exists(connection, ratePeriod.id())) {
                    updateExisting(connection, ratePeriod);
                } else {
                    insertNew(connection, ratePeriod);
                }
                writeAuditLog(connection, ratePeriod);
                connection.commit();
            } catch (Exception exception) {
                connection.rollback();
                throw exception;
            } finally {
                connection.setAutoCommit(previousAutoCommit);
            }
        } catch (SQLException exception) {
            throw new IllegalStateException("Unable to save rate period.", exception);
        }
    }

    @Override
    public void delete(UUID id) {
        Objects.requireNonNull(id, "id cannot be null");
        try (Connection connection = databaseManager.openConnection();
             PreparedStatement statement = connection.prepareStatement("UPDATE rate_periods SET active = FALSE, updated_at = CURRENT_TIMESTAMP WHERE id = ?")) {
            statement.setString(1, id.toString());
            statement.executeUpdate();
        } catch (SQLException exception) {
            throw new IllegalStateException("Unable to delete rate period " + id + ".", exception);
        }
    }

    private boolean exists(Connection connection, UUID id) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("SELECT COUNT(*) FROM rate_periods WHERE id = ?")) {
            statement.setString(1, id.toString());
            try (ResultSet resultSet = statement.executeQuery()) {
                resultSet.next();
                return resultSet.getInt(1) > 0;
            }
        }
    }

    private void insertNew(Connection connection, RatePeriod period) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                INSERT INTO rate_periods (id, effective_from, effective_to, hourly_rate, currency_code, notes, active)
                VALUES (?, ?, ?, ?, ?, ?, TRUE)
                """)) {
            statement.setString(1, period.id().toString());
            statement.setDate(2, Date.valueOf(period.effectiveFrom()));
            if (period.effectiveTo() == null) statement.setDate(3, null); else statement.setDate(3, Date.valueOf(period.effectiveTo()));
            statement.setBigDecimal(4, period.hourlyRate());
            statement.setString(5, period.currency().getCurrencyCode());
            statement.setString(6, period.notes());
            statement.executeUpdate();
        }
    }

    private void updateExisting(Connection connection, RatePeriod period) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                UPDATE rate_periods
                SET effective_from = ?, effective_to = ?, hourly_rate = ?, currency_code = ?, notes = ?, active = TRUE, updated_at = CURRENT_TIMESTAMP
                WHERE id = ?
                """)) {
            statement.setDate(1, Date.valueOf(period.effectiveFrom()));
            if (period.effectiveTo() == null) statement.setDate(2, null); else statement.setDate(2, Date.valueOf(period.effectiveTo()));
            statement.setBigDecimal(3, period.hourlyRate());
            statement.setString(4, period.currency().getCurrencyCode());
            statement.setString(5, period.notes());
            statement.setString(6, period.id().toString());
            statement.executeUpdate();
        }
    }

    private void writeAuditLog(Connection connection, RatePeriod period) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                INSERT INTO audit_logs (id, event_type, event_summary, entity_type, entity_id)
                VALUES (?, ?, ?, ?, ?)
                """)) {
            statement.setString(1, UUID.randomUUID().toString());
            statement.setString(2, "RATE_PERIOD_SAVED");
            statement.setString(3, "Saved hourly rate " + period.currency().getCurrencyCode() + " " + period.hourlyRate() + " effective " + period.displayRange() + ".");
            statement.setString(4, "rate_periods");
            statement.setString(5, period.id().toString());
            statement.executeUpdate();
        }
    }

    private RatePeriod mapRatePeriod(ResultSet resultSet) throws SQLException {
        Date effectiveTo = resultSet.getDate("effective_to");
        return new RatePeriod(
                UUID.fromString(resultSet.getString("id")),
                resultSet.getDate("effective_from").toLocalDate(),
                effectiveTo == null ? null : effectiveTo.toLocalDate(),
                resultSet.getBigDecimal("hourly_rate"),
                Currency.getInstance(resultSet.getString("currency_code")),
                resultSet.getString("notes")
        );
    }
}
