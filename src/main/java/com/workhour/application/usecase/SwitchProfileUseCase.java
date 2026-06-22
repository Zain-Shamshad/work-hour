package com.workhour.application.usecase;

import com.workhour.application.repository.ProfileRepository;
import com.workhour.application.repository.UserSettingsRepository;
import com.workhour.domain.profile.Profile;
import com.workhour.domain.settings.UserSettings;

import java.util.Objects;
import java.util.UUID;

public final class SwitchProfileUseCase {
    private final ProfileRepository profileRepository;
    private final UserSettingsRepository userSettingsRepository;
    public SwitchProfileUseCase(ProfileRepository profileRepository, UserSettingsRepository userSettingsRepository) {
        this.profileRepository = Objects.requireNonNull(profileRepository, "profileRepository cannot be null");
        this.userSettingsRepository = Objects.requireNonNull(userSettingsRepository, "userSettingsRepository cannot be null");
    }
    public UserSettings execute(UUID profileId) {
        Objects.requireNonNull(profileId, "profileId cannot be null");
        Profile profile = profileRepository.findById(profileId)
                .orElseThrow(() -> new IllegalArgumentException("Profile was not found: " + profileId));
        if (!profile.active()) {
            throw new IllegalArgumentException("Cannot switch to an inactive profile: " + profile.displayName());
        }
        UserSettings current = userSettingsRepository.load();
        UserSettings updated = current.withCurrentProfile(profileId);
        userSettingsRepository.save(updated);
        return updated;
    }
}
