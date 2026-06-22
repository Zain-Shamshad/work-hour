package com.workhour.application.usecase;

import com.workhour.application.dashboard.DashboardSummary;
import com.workhour.application.repository.ProfileRepository;
import com.workhour.application.repository.UserSettingsRepository;
import com.workhour.application.repository.WorkEntryRepository;
import com.workhour.domain.model.WorkEntry;
import com.workhour.domain.payroll.PayrollReport;
import com.workhour.domain.profile.Profile;
import com.workhour.domain.settings.UserSettings;
import com.workhour.domain.value.WorkDuration;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

public final class LoadDashboardSummaryUseCase {
    private final WorkEntryRepository workEntryRepository;
    private final UserSettingsRepository userSettingsRepository;
    private final ProfileRepository profileRepository;
    private final LoadPayrollReportUseCase loadPayrollReportUseCase;

    public LoadDashboardSummaryUseCase(
            WorkEntryRepository workEntryRepository,
            UserSettingsRepository userSettingsRepository,
            ProfileRepository profileRepository,
            LoadPayrollReportUseCase loadPayrollReportUseCase
    ) {
        this.workEntryRepository = Objects.requireNonNull(workEntryRepository, "workEntryRepository cannot be null");
        this.userSettingsRepository = Objects.requireNonNull(userSettingsRepository, "userSettingsRepository cannot be null");
        this.profileRepository = Objects.requireNonNull(profileRepository, "profileRepository cannot be null");
        this.loadPayrollReportUseCase = Objects.requireNonNull(loadPayrollReportUseCase, "loadPayrollReportUseCase cannot be null");
    }

    public DashboardSummary execute(LocalDate today) {
        Objects.requireNonNull(today, "today cannot be null");
        UserSettings settings = userSettingsRepository.load();
        Profile profile = profileRepository.findById(settings.currentProfileId())
                .orElse(new Profile(settings.currentProfileId(), "Current Profile", "", true));
        ExpectedHoursCalculator calculator = new ExpectedHoursCalculator(settings);
        LocalDate weekStart = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        LocalDate weekEnd = weekStart.plusDays(6);
        YearMonth month = YearMonth.from(today);
        LocalDate monthStart = month.atDay(1);
        LocalDate monthEnd = month.atEndOfMonth();
        LocalDate yearStart = LocalDate.of(today.getYear(), 1, 1);
        LocalDate yearEnd = LocalDate.of(today.getYear(), 12, 31);

        WorkDuration weekWorked = total(weekStart, weekEnd);
        WorkDuration monthWorked = total(monthStart, monthEnd);
        WorkDuration yearWorked = total(yearStart, yearEnd);
        WorkDuration weekExpected = calculator.expectedForRange(weekStart, weekEnd);
        WorkDuration monthExpected = calculator.expectedForRange(monthStart, monthEnd);
        WorkDuration yearExpected = calculator.expectedForRange(yearStart, yearEnd);

        List<WorkEntry> todayEntries = workEntryRepository.findActiveBetween(today, today);
        WorkDuration todayWorked = WorkDuration.ofMinutes(todayEntries.stream().mapToInt(entry -> entry.duration().totalMinutes()).sum());
        boolean todayExpected = !isWeekend(today) && settings.expectedWorkMinutesPerDay() > 0;
        boolean todayHasEntry = todayWorked.totalMinutes() > 0;
        String todayStatus = todayExpected
                ? (todayHasEntry ? "Today's time is added." : "Today's time is not added yet.")
                : (isWeekend(today) ? "Today is weekend; no expected hours unless you add an exception." : "No expected hours configured for today.");

        PayrollReport monthPayroll = loadPayrollReportUseCase.execute(monthStart, monthEnd, settings.displayCurrency());
        BigDecimal monthPay = monthPayroll.summary().convertedGrossTotal();
        BigDecimal expectedPay = monthPayroll.summary().expectedConvertedGrossTotal();
        String payVariance = monthPayroll.summary().payVarianceLabel();

        return new DashboardSummary(
                profile.displayName(),
                profile.role(),
                profile.employeeCode(),
                WorkDuration.ofMinutes(profile.expectedWorkMinutesPerDay()),
                today,
                todayExpected,
                todayHasEntry,
                todayWorked,
                todayStatus,
                weekWorked,
                weekExpected,
                calculator.varianceLabel(weekWorked, weekExpected),
                monthWorked,
                monthExpected,
                calculator.varianceLabel(monthWorked, monthExpected),
                yearWorked,
                yearExpected,
                calculator.varianceLabel(yearWorked, yearExpected),
                monthPay,
                expectedPay,
                payVariance,
                settings.displayCurrency(),
                monthPayroll.summary().issueCount(),
                monthCalendarCells(today, settings),
                lastSixMonthPoints(today, settings)
        );
    }

    private WorkDuration total(LocalDate start, LocalDate end) {
        List<WorkEntry> entries = workEntryRepository.findActiveBetween(start, end);
        int minutes = entries.stream().mapToInt(entry -> entry.duration().totalMinutes()).sum();
        return WorkDuration.ofMinutes(minutes);
    }

    private List<DashboardSummary.DayCell> monthCalendarCells(LocalDate today, UserSettings settings) {
        YearMonth current = YearMonth.from(today);
        LocalDate first = current.atDay(1);
        LocalDate gridStart = first.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        LocalDate last = current.atEndOfMonth();
        LocalDate gridEnd = last.with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY));
        Map<LocalDate, WorkEntry> byDate = workEntryRepository.findActiveBetween(gridStart, gridEnd)
                .stream()
                .collect(Collectors.toMap(WorkEntry::workDate, Function.identity(), (left, right) -> left));
        List<DashboardSummary.DayCell> cells = new ArrayList<>();
        for (LocalDate date = gridStart; !date.isAfter(gridEnd); date = date.plusDays(1)) {
            WorkEntry entry = byDate.get(date);
            cells.add(new DashboardSummary.DayCell(
                    date,
                    YearMonth.from(date).equals(current),
                    !isWeekend(date) && settings.expectedWorkMinutesPerDay() > 0,
                    entry != null && entry.duration().totalMinutes() > 0,
                    entry == null ? WorkDuration.zero() : entry.duration()
            ));
        }
        return List.copyOf(cells);
    }

    private List<DashboardSummary.ChartPoint> lastSixMonthPoints(LocalDate today, UserSettings settings) {
        ExpectedHoursCalculator calculator = new ExpectedHoursCalculator(settings);
        List<DashboardSummary.ChartPoint> points = new ArrayList<>();
        YearMonth start = YearMonth.from(today).minusMonths(5);
        for (int i = 0; i < 6; i++) {
            YearMonth month = start.plusMonths(i);
            LocalDate monthStart = month.atDay(1);
            LocalDate monthEnd = month.atEndOfMonth();
            points.add(new DashboardSummary.ChartPoint(
                    month.getMonth().toString().substring(0, 3),
                    total(monthStart, monthEnd),
                    calculator.expectedForRange(monthStart, monthEnd)
            ));
        }
        return List.copyOf(points);
    }

    private boolean isWeekend(LocalDate date) {
        DayOfWeek dayOfWeek = date.getDayOfWeek();
        return dayOfWeek == DayOfWeek.SATURDAY || dayOfWeek == DayOfWeek.SUNDAY;
    }
}
