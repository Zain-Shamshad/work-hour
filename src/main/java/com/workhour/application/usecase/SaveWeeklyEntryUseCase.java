package com.workhour.application.usecase;

import com.workhour.application.repository.WorkEntryRepository;
import com.workhour.application.timesheet.SaveWeeklyEntryCommand;
import com.workhour.application.timesheet.SaveWeeklyEntryResult;
import com.workhour.domain.model.DayType;
import com.workhour.domain.model.WorkEntry;
import com.workhour.domain.validation.ValidationIssue;
import com.workhour.domain.validation.ValidationResult;
import com.workhour.domain.value.WorkDuration;

import java.time.DayOfWeek;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

public final class SaveWeeklyEntryUseCase {

    private final WorkEntryRepository workEntryRepository;

    public SaveWeeklyEntryUseCase(WorkEntryRepository workEntryRepository) {
        this.workEntryRepository = Objects.requireNonNull(workEntryRepository, "workEntryRepository cannot be null");
    }

    public SaveWeeklyEntryResult execute(SaveWeeklyEntryCommand command) {
        Objects.requireNonNull(command, "command cannot be null");

        ValidationResult validationResult = ValidationResult.ok();
        WorkDuration duration = parseDuration(command.durationText(), validationResult);
        Set<String> tags = parseTags(command.tags());

        validateBusinessRules(command, duration, validationResult);

        if (validationResult.hasErrors()) {
            return SaveWeeklyEntryResult.notSaved(validationResult);
        }

        UUID id = resolveEntryId(command);
        WorkEntry entry = new WorkEntry(
                id,
                command.workDate(),
                command.dayType(),
                duration,
                tags,
                command.notes(),
                "Manual weekly editor"
        );

        workEntryRepository.save(entry);
        return SaveWeeklyEntryResult.saved(id, validationResult);
    }

    private UUID resolveEntryId(SaveWeeklyEntryCommand command) {
        if (command.entryId().isPresent()) {
            return command.entryId().get();
        }
        return workEntryRepository.findActiveByWorkDate(command.workDate())
                .map(WorkEntry::id)
                .orElseGet(UUID::randomUUID);
    }

    private WorkDuration parseDuration(String durationText, ValidationResult validationResult) {
        try {
            String value = durationText == null || durationText.isBlank() ? "0:00" : durationText.trim();
            return WorkDuration.parseHoursMinutes(value);
        } catch (IllegalArgumentException exception) {
            validationResult.add(ValidationIssue.error(
                    "INVALID_DURATION",
                    "duration",
                    exception.getMessage()
            ));
            return WorkDuration.zero();
        }
    }

    private void validateBusinessRules(SaveWeeklyEntryCommand command, WorkDuration duration, ValidationResult validationResult) {
        if (command.workDate().getDayOfWeek() == DayOfWeek.SATURDAY || command.workDate().getDayOfWeek() == DayOfWeek.SUNDAY) {
            if (duration.totalMinutes() > 0 && command.dayType() == DayType.WEEKEND_OFF) {
                validationResult.add(ValidationIssue.error(
                        "WEEKEND_OFF_WITH_HOURS",
                        "dayType",
                        "Weekend-off rows cannot have paid minutes. Change day type to WEEKEND_WORKED or set duration to 0:00."
                ));
            }
            if (duration.totalMinutes() > 0 && command.dayType() == DayType.NORMAL_WORK_DAY) {
                validationResult.add(ValidationIssue.warning(
                        "WEEKEND_NORMAL_WORK_DAY",
                        "dayType",
                        "This is a weekend date. Consider using WEEKEND_WORKED so payroll rules can apply correctly."
                ));
            }
        }

        if (duration.totalMinutes() == 0 && command.dayType() == DayType.NORMAL_WORK_DAY) {
            validationResult.add(ValidationIssue.warning(
                    "ZERO_NORMAL_WORK_DAY",
                    "duration",
                    "Normal work day has 0:00 duration. This is allowed, but verify it is intentional."
            ));
        }

        if ((command.dayType() == DayType.PAID_HOLIDAY || command.dayType() == DayType.FATHERHOOD_LEAVE || command.dayType() == DayType.GIFT_DAY_OFF)
                && duration.totalMinutes() == 0) {
            validationResult.add(ValidationIssue.warning(
                    "PAID_LEAVE_WITHOUT_HOURS",
                    "duration",
                    "Paid leave entry has no configured paid hours yet."
            ));
        }
    }

    private Set<String> parseTags(String rawTags) {
        if (rawTags == null || rawTags.isBlank()) {
            return Set.of();
        }
        return Arrays.stream(rawTags.split(","))
                .map(String::trim)
                .filter(tag -> !tag.isBlank())
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }
}
