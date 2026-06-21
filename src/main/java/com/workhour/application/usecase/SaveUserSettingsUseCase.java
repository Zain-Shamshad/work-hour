package com.workhour.application.usecase;

import com.workhour.application.repository.UserSettingsRepository;
import com.workhour.domain.settings.UserSettings;

import java.util.Objects;

public final class SaveUserSettingsUseCase {
    private final UserSettingsRepository repository;

    public SaveUserSettingsUseCase(UserSettingsRepository repository) {
        this.repository = Objects.requireNonNull(repository, "repository cannot be null");
    }

    public void execute(UserSettings settings) {
        repository.save(Objects.requireNonNull(settings, "settings cannot be null"));
    }
}
