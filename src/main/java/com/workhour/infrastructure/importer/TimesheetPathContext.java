package com.workhour.infrastructure.importer;

import com.workhour.domain.validation.ValidationIssue;

import java.time.LocalDate;
import java.time.Month;
import java.util.List;
import java.util.Optional;

record TimesheetPathContext(
        Optional<Integer> year,
        Optional<Month> folderMonth,
        Optional<Month> fileNameMonth,
        Optional<Integer> startDay,
        Optional<Integer> endDay,
        Optional<LocalDate> declaredStartDate,
        Optional<LocalDate> declaredEndDate,
        List<ValidationIssue> issues,
        List<String> attempts
) {
}
