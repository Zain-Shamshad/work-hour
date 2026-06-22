package com.workhour.application.usecase;

import com.workhour.application.repository.ProfileRepository;
import com.workhour.domain.profile.Profile;

import java.util.Objects;

public final class SaveProfileUseCase {
    private final ProfileRepository profileRepository;
    public SaveProfileUseCase(ProfileRepository profileRepository) {
        this.profileRepository = Objects.requireNonNull(profileRepository, "profileRepository cannot be null");
    }
    public Profile execute(Profile profile) { return profileRepository.save(profile); }
}
