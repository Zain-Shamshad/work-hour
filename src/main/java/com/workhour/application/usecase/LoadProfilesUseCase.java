package com.workhour.application.usecase;

import com.workhour.application.repository.ProfileRepository;
import com.workhour.domain.profile.Profile;

import java.util.List;
import java.util.Objects;

public final class LoadProfilesUseCase {
    private final ProfileRepository profileRepository;
    public LoadProfilesUseCase(ProfileRepository profileRepository) {
        this.profileRepository = Objects.requireNonNull(profileRepository, "profileRepository cannot be null");
    }
    public List<Profile> execute() { return profileRepository.findActiveProfiles(); }
}
