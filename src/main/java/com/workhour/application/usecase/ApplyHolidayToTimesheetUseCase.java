package com.workhour.application.usecase;

import com.workhour.application.repository.WorkEntryRepository;
import com.workhour.domain.configuration.Holiday;
import com.workhour.domain.model.WorkEntry;

import java.util.Objects;
import java.util.UUID;

public final class ApplyHolidayToTimesheetUseCase {
    private final WorkEntryRepository workEntryRepository;

    public ApplyHolidayToTimesheetUseCase(WorkEntryRepository workEntryRepository) {
        this.workEntryRepository = Objects.requireNonNull(workEntryRepository, "workEntryRepository cannot be null");
    }

    public void execute(Holiday holiday) {
        Objects.requireNonNull(holiday, "holiday cannot be null");
        WorkEntry entry = new WorkEntry(
                UUID.randomUUID(),
                holiday.holidayDate(),
                holiday.dayType(),
                holiday.paidDuration(),
                holiday.tags(),
                buildNotes(holiday),
                "Configured holiday: " + holiday.name()
        );
        workEntryRepository.save(entry);
    }

    private String buildNotes(Holiday holiday) {
        String notes = holiday.notes();
        if (notes == null || notes.isBlank()) {
            return "Holiday applied from Holiday Management: " + holiday.name();
        }
        return "Holiday applied from Holiday Management: " + holiday.name() + " | " + notes;
    }
}
