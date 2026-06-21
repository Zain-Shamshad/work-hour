package com.workhour.application.usecase;

import com.workhour.application.repository.UserSettingsRepository;
import com.workhour.domain.settings.UserSettings;

import java.util.Objects;

public final class LoadUserSettingsUseCase {
    private final UserSettingsRepository repository;

    public LoadUserSettingsUseCase(UserSettingsRepository repository) {
        this.repository = Objects.requireNonNull(repository, "repository cannot be null");
    }

    public UserSettings execute() {
        return repository.load();
    }
}
