package com.workhour.application.usecase;

import com.workhour.application.repository.CurrencyConversionRateRepository;
import com.workhour.application.repository.RatePeriodRepository;
import com.workhour.domain.model.DayType;
import com.workhour.domain.model.WorkEntry;
import com.workhour.domain.payroll.CurrencyConversionRate;
import com.workhour.domain.payroll.RatePeriod;
import com.workhour.domain.value.WorkDuration;
import com.workhour.infrastructure.repository.InMemoryWorkEntryRepository;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Currency;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LoadPayrollReportUseCaseTest {

    @Test
    void calculatesPayrollWithEffectiveRateAndCurrencyConversion() {
        InMemoryWorkEntryRepository workEntries = new InMemoryWorkEntryRepository();
        workEntries.save(new WorkEntry(
                UUID.randomUUID(),
                LocalDate.of(2026, 6, 15),
                DayType.NORMAL_WORK_DAY,
                WorkDuration.parseHoursMinutes("06:00"),
                Set.of(),
                "",
                null
        ));

        RatePeriodRepository rates = new SingleRateRepository(new RatePeriod(
                UUID.randomUUID(),
                LocalDate.of(2026, 1, 1),
                null,
                new BigDecimal("27.00"),
                Currency.getInstance("USD"),
                "Test rate"
        ));

        CurrencyConversionRateRepository conversions = new SingleConversionRepository(new CurrencyConversionRate(
                UUID.randomUUID(),
                Currency.getInstance("USD"),
                Currency.getInstance("GBP"),
                new BigDecimal("0.73415"),
                LocalDate.of(2026, 1, 1),
                "Test conversion"
        ));

        LoadPayrollReportUseCase useCase = new LoadPayrollReportUseCase(workEntries, rates, conversions);
        var report = useCase.execute(LocalDate.of(2026, 6, 1), LocalDate.of(2026, 6, 30), Currency.getInstance("GBP"));

        assertEquals("6:00", report.summary().totalHours().toString());
        assertEquals(new BigDecimal("162.00"), report.summary().sourceGrossTotal());
        assertEquals(new BigDecimal("118.93"), report.summary().convertedGrossTotal());
        assertTrue(report.issues().isEmpty());
    }

    private record SingleRateRepository(RatePeriod period) implements RatePeriodRepository {
        @Override public List<RatePeriod> findAll() { return List.of(period); }
        @Override public Optional<RatePeriod> findApplicableRate(LocalDate workDate) { return period.appliesTo(workDate) ? Optional.of(period) : Optional.empty(); }
        @Override public void save(RatePeriod ratePeriod) { }
        @Override public void delete(UUID id) { }
    }

    private record SingleConversionRepository(CurrencyConversionRate rate) implements CurrencyConversionRateRepository {
        @Override public List<CurrencyConversionRate> findAll() { return List.of(rate); }
        @Override public Optional<CurrencyConversionRate> findApplicableRate(Currency fromCurrency, Currency toCurrency, LocalDate workDate) { return rate.appliesTo(fromCurrency, toCurrency, workDate) ? Optional.of(rate) : Optional.empty(); }
        @Override public void save(CurrencyConversionRate conversionRate) { }
        @Override public void delete(UUID id) { }
    }
}
