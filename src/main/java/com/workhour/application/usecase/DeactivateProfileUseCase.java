package com.workhour.application.usecase;

import com.workhour.application.repository.ProfileRepository;

import java.util.Objects;
import java.util.UUID;

public final class DeactivateProfileUseCase {
    private final ProfileRepository profileRepository;
    public DeactivateProfileUseCase(ProfileRepository profileRepository) {
        this.profileRepository = Objects.requireNonNull(profileRepository, "profileRepository cannot be null");
    }
    public void execute(UUID profileId) { profileRepository.deactivate(Objects.requireNonNull(profileId)); }
}
