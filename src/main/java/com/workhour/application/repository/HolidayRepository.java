package com.workhour.application.repository;

import com.workhour.domain.configuration.Holiday;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface HolidayRepository {
    List<Holiday> findBetween(LocalDate startDate, LocalDate endDate);
    List<Holiday> findAllActive();
    Optional<Holiday> findByDate(LocalDate date);
    void save(Holiday holiday);
    void deactivate(UUID id);
}
