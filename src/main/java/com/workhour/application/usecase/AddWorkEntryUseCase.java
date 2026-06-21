package com.workhour.application.usecase;

import com.workhour.application.repository.WorkEntryRepository;
import com.workhour.domain.model.WorkEntry;
import com.workhour.domain.validation.ValidationIssue;
import com.workhour.domain.validation.ValidationResult;

import java.util.Objects;

public final class AddWorkEntryUseCase {

    private final WorkEntryRepository workEntryRepository;

    public AddWorkEntryUseCase(WorkEntryRepository workEntryRepository) {
        this.workEntryRepository = Objects.requireNonNull(workEntryRepository, "workEntryRepository cannot be null");
    }

    public ValidationResult execute(WorkEntry workEntry) {
        Objects.requireNonNull(workEntry, "workEntry cannot be null");

        ValidationResult result = ValidationResult.ok();

        workEntryRepository.findByWorkDate(workEntry.workDate())
                .ifPresent(existing -> result.add(ValidationIssue.error(
                        "DUPLICATE_WORK_DATE",
                        "workDate",
                        "A work entry already exists for " + workEntry.workDate() + ". Choose merge, replace, or skip."
                )));

        if (result.hasErrors()) {
            return result;
        }

        workEntryRepository.save(workEntry);
        return result;
    }
}
