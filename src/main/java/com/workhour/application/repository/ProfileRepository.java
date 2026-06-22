package com.workhour.application.repository;

import com.workhour.domain.profile.Profile;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ProfileRepository {
    List<Profile> findActiveProfiles();
    Optional<Profile> findById(UUID id);
    Profile save(Profile profile);
    void deactivate(UUID profileId);
}
