package com.workhour.domain.profile;

import java.util.Objects;
import java.util.UUID;

public record Profile(
        UUID id,
        String displayName,
        String role,
        String areasOfExpertise,
        String skillSets,
        String profilePicturePath,
        Integer age,
        String gender,
        String employeeCode,
        String workEmail,
        String personalEmail,
        String workPhone,
        String personalPhone,
        String linkedInUrl,
        String temporaryAddress,
        String permanentAddress,
        String additionalDetails,
        String notes,
        boolean active,
        int expectedWorkMinutesPerDay
) {
    public Profile {
        id = id == null ? UUID.randomUUID() : id;
        displayName = clean(displayName);
        if (displayName.isBlank()) {
            throw new IllegalArgumentException("Profile name is required.");
        }
        role = clean(role);
        areasOfExpertise = clean(areasOfExpertise);
        skillSets = clean(skillSets);
        profilePicturePath = clean(profilePicturePath);
        gender = clean(gender);
        employeeCode = clean(employeeCode);
        workEmail = clean(workEmail);
        personalEmail = clean(personalEmail);
        workPhone = clean(workPhone);
        personalPhone = clean(personalPhone);
        linkedInUrl = clean(linkedInUrl);
        temporaryAddress = clean(temporaryAddress);
        permanentAddress = clean(permanentAddress);
        additionalDetails = clean(additionalDetails);
        notes = clean(notes);
        if (age != null && (age < 0 || age > 130)) {
            throw new IllegalArgumentException("Age must be between 0 and 130.");
        }
        if (expectedWorkMinutesPerDay < 0 || expectedWorkMinutesPerDay > 24 * 60) {
            throw new IllegalArgumentException("Expected work minutes per day must be between 0 and 1440.");
        }
        Objects.requireNonNull(id, "id cannot be null");
    }

    public Profile(UUID id, String displayName, String notes, boolean active) {
        this(id, displayName, "", "", "", "", null, "", "", "", "", "", "", "", "", "", "", notes, active, 8 * 60);
    }

    public String expectedWorkDurationText() {
        int hours = expectedWorkMinutesPerDay / 60;
        int minutes = expectedWorkMinutesPerDay % 60;
        return "%d:%02d".formatted(hours, minutes);
    }

    public String employeeIdentityLine() {
        String code = employeeCode.isBlank() ? "No code" : employeeCode;
        String roleText = role.isBlank() ? "No role set" : role;
        return code + " • " + roleText;
    }

    private static String clean(String value) {
        return value == null ? "" : value.strip();
    }

    @Override
    public String toString() {
        return displayName;
    }
}
