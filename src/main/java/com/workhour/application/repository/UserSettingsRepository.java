package com.workhour.application.repository;

import com.workhour.domain.settings.UserSettings;

public interface UserSettingsRepository {
    UserSettings load();
    void save(UserSettings settings);
}
