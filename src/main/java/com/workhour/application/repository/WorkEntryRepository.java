package com.workhour.application.repository;

import com.workhour.domain.model.WorkEntry;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface WorkEntryRepository {

    Optional<WorkEntry> findById(UUID id);

    Optional<WorkEntry> findByWorkDate(LocalDate workDate);

    default Optional<WorkEntry> findActiveByWorkDate(LocalDate workDate) {
        return findByWorkDate(workDate);
    }

    List<WorkEntry> findBetween(LocalDate startDate, LocalDate endDate);

    default List<WorkEntry> findActiveBetween(LocalDate startDate, LocalDate endDate) {
        return findBetween(startDate, endDate);
    }

    void save(WorkEntry workEntry);
}
