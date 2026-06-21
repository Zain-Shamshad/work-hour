package com.workhour.application.repository;

import com.workhour.domain.payroll.RatePeriod;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface RatePeriodRepository {
    List<RatePeriod> findAll();
    Optional<RatePeriod> findApplicableRate(LocalDate workDate);
    void save(RatePeriod ratePeriod);
    void delete(UUID id);
}
