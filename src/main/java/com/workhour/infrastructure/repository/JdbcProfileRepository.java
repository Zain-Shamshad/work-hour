package com.workhour.infrastructure.repository;

import com.workhour.application.repository.ProfileRepository;
import com.workhour.domain.profile.Profile;
import com.workhour.infrastructure.database.DatabaseManager;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

public final class JdbcProfileRepository implements ProfileRepository {
    private final DatabaseManager databaseManager;

    public JdbcProfileRepository(DatabaseManager databaseManager) {
        this.databaseManager = Objects.requireNonNull(databaseManager, "databaseManager cannot be null");
        this.databaseManager.initializeSchema();
    }

    @Override
    public List<Profile> findActiveProfiles() {
        try (Connection connection = databaseManager.openConnection();
             PreparedStatement statement = connection.prepareStatement("""
                     SELECT *
                     FROM profiles
                     WHERE active = TRUE
                     ORDER BY CASE WHEN id = '00000000-0000-0000-0000-000000000001' THEN 0 ELSE 1 END,
                              LOWER(display_name)
                     """)) {
            try (ResultSet rs = statement.executeQuery()) {
                List<Profile> profiles = new ArrayList<>();
                while (rs.next()) {
                    profiles.add(map(rs));
                }
                return List.copyOf(profiles);
            }
        } catch (SQLException exception) {
            throw new IllegalStateException("Unable to load profiles.", exception);
        }
    }

    @Override
    public Optional<Profile> findById(UUID id) {
        try (Connection connection = databaseManager.openConnection();
             PreparedStatement statement = connection.prepareStatement("""
                     SELECT *
                     FROM profiles
                     WHERE id = ?
                     LIMIT 1
                     """)) {
            statement.setString(1, id.toString());
            try (ResultSet rs = statement.executeQuery()) {
                return rs.next() ? Optional.of(map(rs)) : Optional.empty();
            }
        } catch (SQLException exception) {
            throw new IllegalStateException("Unable to load profile " + id + ".", exception);
        }
    }

    @Override
    public Profile save(Profile profile) {
        Objects.requireNonNull(profile, "profile cannot be null");
        try (Connection connection = databaseManager.openConnection()) {
            boolean oldAutoCommit = connection.getAutoCommit();
            connection.setAutoCommit(false);
            try {
                try (PreparedStatement statement = connection.prepareStatement("""
                        MERGE INTO profiles (
                            id, display_name, role, areas_of_expertise, skill_sets, profile_picture_path, age,
                            gender, employee_code, work_email, personal_email, work_phone, personal_phone,
                            linkedin_url, temporary_address, permanent_address, additional_details,
                            expected_work_minutes_per_day, notes, active, created_at, updated_at
                        ) KEY(id)
                        VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?,
                                COALESCE((SELECT created_at FROM profiles WHERE id = ?), CURRENT_TIMESTAMP), CURRENT_TIMESTAMP)
                        """)) {
                    int i = 1;
                    statement.setString(i++, profile.id().toString());
                    statement.setString(i++, profile.displayName());
                    statement.setString(i++, profile.role());
                    statement.setString(i++, profile.areasOfExpertise());
                    statement.setString(i++, profile.skillSets());
                    statement.setString(i++, profile.profilePicturePath());
                    if (profile.age() == null) statement.setNull(i++, java.sql.Types.INTEGER); else statement.setInt(i++, profile.age());
                    statement.setString(i++, profile.gender());
                    statement.setString(i++, profile.employeeCode());
                    statement.setString(i++, profile.workEmail());
                    statement.setString(i++, profile.personalEmail());
                    statement.setString(i++, profile.workPhone());
                    statement.setString(i++, profile.personalPhone());
                    statement.setString(i++, profile.linkedInUrl());
                    statement.setString(i++, profile.temporaryAddress());
                    statement.setString(i++, profile.permanentAddress());
                    statement.setString(i++, profile.additionalDetails());
                    statement.setInt(i++, profile.expectedWorkMinutesPerDay());
                    statement.setString(i++, profile.notes());
                    statement.setBoolean(i++, profile.active());
                    statement.setString(i, profile.id().toString());
                    statement.executeUpdate();
                }
                audit(connection, "PROFILE_SAVED", "Profile saved: " + profile.displayName() + " (expected/day " + profile.expectedWorkDurationText() + ")", profile.id());
                connection.commit();
                return profile;
            } catch (Exception exception) {
                connection.rollback();
                throw exception;
            } finally {
                connection.setAutoCommit(oldAutoCommit);
            }
        } catch (SQLException exception) {
            throw new IllegalStateException("Unable to save profile.", exception);
        }
    }

    @Override
    public void deactivate(UUID profileId) {
        Objects.requireNonNull(profileId, "profileId cannot be null");
        if (profileId.toString().equals("00000000-0000-0000-0000-000000000001")) {
            throw new IllegalArgumentException("The default profile cannot be deactivated.");
        }
        try (Connection connection = databaseManager.openConnection()) {
            boolean oldAutoCommit = connection.getAutoCommit();
            connection.setAutoCommit(false);
            try (PreparedStatement statement = connection.prepareStatement("""
                    UPDATE profiles
                    SET active = FALSE, updated_at = CURRENT_TIMESTAMP
                    WHERE id = ?
                    """)) {
                statement.setString(1, profileId.toString());
                statement.executeUpdate();
                audit(connection, "PROFILE_DEACTIVATED", "Profile deactivated: " + profileId, profileId);
                connection.commit();
            } catch (Exception exception) {
                connection.rollback();
                throw exception;
            } finally {
                connection.setAutoCommit(oldAutoCommit);
            }
        } catch (SQLException exception) {
            throw new IllegalStateException("Unable to deactivate profile.", exception);
        }
    }

    private Profile map(ResultSet rs) throws SQLException {
        Integer age = (Integer) rs.getObject("age");
        return new Profile(
                UUID.fromString(rs.getString("id")),
                rs.getString("display_name"),
                value(rs, "role"),
                value(rs, "areas_of_expertise"),
                value(rs, "skill_sets"),
                value(rs, "profile_picture_path"),
                age,
                value(rs, "gender"),
                value(rs, "employee_code"),
                value(rs, "work_email"),
                value(rs, "personal_email"),
                value(rs, "work_phone"),
                value(rs, "personal_phone"),
                value(rs, "linkedin_url"),
                value(rs, "temporary_address"),
                value(rs, "permanent_address"),
                value(rs, "additional_details"),
                value(rs, "notes"),
                rs.getBoolean("active"),
                rs.getInt("expected_work_minutes_per_day")
        );
    }

    private String value(ResultSet rs, String column) throws SQLException {
        String value = rs.getString(column);
        return value == null ? "" : value;
    }

    private void audit(Connection connection, String type, String summary, UUID profileId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                INSERT INTO audit_logs (id, event_type, event_summary, entity_type, entity_id)
                VALUES (?, ?, ?, ?, ?)
                """)) {
            statement.setString(1, UUID.randomUUID().toString());
            statement.setString(2, type);
            statement.setString(3, summary);
            statement.setString(4, "profiles");
            statement.setString(5, profileId.toString());
            statement.executeUpdate();
        }
    }
}
