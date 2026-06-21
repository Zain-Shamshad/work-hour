package com.workhour.application.repository;

import com.workhour.domain.configuration.WorkTag;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface WorkTagRepository {
    List<WorkTag> findAllActive();
    Optional<WorkTag> findActiveByName(String name);
    void save(WorkTag tag);
    void deactivate(UUID id);
}
