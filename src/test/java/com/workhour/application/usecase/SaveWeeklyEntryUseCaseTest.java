package com.workhour.application.usecase;

import com.workhour.application.timesheet.SaveWeeklyEntryCommand;
import com.workhour.domain.model.DayType;
import com.workhour.infrastructure.repository.InMemoryWorkEntryRepository;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SaveWeeklyEntryUseCaseTest {

    @Test
    void savesManualEntryWithDurationGreaterThanTwentyFourHours() {
        InMemoryWorkEntryRepository repository = new InMemoryWorkEntryRepository();
        SaveWeeklyEntryUseCase useCase = new SaveWeeklyEntryUseCase(repository);

        var result = useCase.execute(new SaveWeeklyEntryCommand(
                Optional.empty(),
                LocalDate.of(2026, 6, 19),
                DayType.NORMAL_WORK_DAY,
                "29:40",
                "Manual Adjustment",
                "Corrected from weekly editor"
        ));

        assertTrue(result.saved());
        assertTrue(repository.findByWorkDate(LocalDate.of(2026, 6, 19)).isPresent());
    }

    @Test
    void rejectsWeekendOffWithHours() {
        InMemoryWorkEntryRepository repository = new InMemoryWorkEntryRepository();
        SaveWeeklyEntryUseCase useCase = new SaveWeeklyEntryUseCase(repository);

        var result = useCase.execute(new SaveWeeklyEntryCommand(
                Optional.empty(),
                LocalDate.of(2026, 6, 20),
                DayType.WEEKEND_OFF,
                "5:00",
                "",
                ""
        ));

        assertFalse(result.saved());
        assertTrue(result.validationResult().hasErrors());
    }
}
