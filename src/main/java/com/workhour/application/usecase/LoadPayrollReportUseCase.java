package com.workhour.application.usecase;

import com.workhour.application.repository.CurrencyConversionRateRepository;
import com.workhour.application.repository.RatePeriodRepository;
import com.workhour.application.repository.ProfileRepository;
import com.workhour.application.repository.UserSettingsRepository;
import com.workhour.application.repository.WorkEntryRepository;
import com.workhour.application.repository.WorkTagRepository;
import com.workhour.domain.model.DayType;
import com.workhour.domain.model.WorkEntry;
import com.workhour.domain.payroll.CurrencyConversionRate;
import com.workhour.domain.payroll.PayCategory;
import com.workhour.domain.payroll.PayrollDayCalculation;
import com.workhour.domain.payroll.PayrollReport;
import com.workhour.domain.payroll.PayrollReportSummary;
import com.workhour.domain.payroll.RatePeriod;
import com.workhour.domain.profile.Profile;
import com.workhour.domain.value.WorkDuration;
import com.workhour.domain.settings.UserSettings;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Currency;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

public final class LoadPayrollReportUseCase {
    private static final BigDecimal SIXTY = BigDecimal.valueOf(60);
    private static final BigDecimal ONE = BigDecimal.ONE.setScale(2, RoundingMode.HALF_UP);
    private static final BigDecimal TWO = BigDecimal.valueOf(2).setScale(2, RoundingMode.HALF_UP);

    private final WorkEntryRepository workEntryRepository;
    private final RatePeriodRepository ratePeriodRepository;
    private final CurrencyConversionRateRepository currencyRateRepository;
    private final WorkTagRepository workTagRepository;
    private final UserSettingsRepository userSettingsRepository;
    private final ProfileRepository profileRepository;

    public LoadPayrollReportUseCase(WorkEntryRepository workEntryRepository, RatePeriodRepository ratePeriodRepository, CurrencyConversionRateRepository currencyRateRepository) {
        this(workEntryRepository, ratePeriodRepository, currencyRateRepository, null, null);
    }

    public LoadPayrollReportUseCase(WorkEntryRepository workEntryRepository, RatePeriodRepository ratePeriodRepository, CurrencyConversionRateRepository currencyRateRepository, WorkTagRepository workTagRepository) {
        this(workEntryRepository, ratePeriodRepository, currencyRateRepository, workTagRepository, null);
    }

    public LoadPayrollReportUseCase(WorkEntryRepository workEntryRepository, RatePeriodRepository ratePeriodRepository, CurrencyConversionRateRepository currencyRateRepository, WorkTagRepository workTagRepository, UserSettingsRepository userSettingsRepository) {
        this(workEntryRepository, ratePeriodRepository, currencyRateRepository, workTagRepository, userSettingsRepository, null);
    }

    public LoadPayrollReportUseCase(WorkEntryRepository workEntryRepository, RatePeriodRepository ratePeriodRepository, CurrencyConversionRateRepository currencyRateRepository, WorkTagRepository workTagRepository, UserSettingsRepository userSettingsRepository, ProfileRepository profileRepository) {
        this.workEntryRepository = Objects.requireNonNull(workEntryRepository, "workEntryRepository cannot be null");
        this.ratePeriodRepository = Objects.requireNonNull(ratePeriodRepository, "ratePeriodRepository cannot be null");
        this.currencyRateRepository = Objects.requireNonNull(currencyRateRepository, "currencyRateRepository cannot be null");
        this.workTagRepository = workTagRepository;
        this.userSettingsRepository = userSettingsRepository;
        this.profileRepository = profileRepository;
    }

    public PayrollReport execute(LocalDate startDate, LocalDate endDate, Currency displayCurrency) {
        Objects.requireNonNull(startDate, "startDate cannot be null");
        Objects.requireNonNull(endDate, "endDate cannot be null");
        Objects.requireNonNull(displayCurrency, "displayCurrency cannot be null");
        if (endDate.isBefore(startDate)) {
            throw new IllegalArgumentException("End date cannot be before start date.");
        }

        RoundingMode roundingMode = configuredRoundingMode();
        int moneyScale = configuredMoneyScale();

        List<WorkEntry> entries = workEntryRepository.findActiveBetween(startDate, endDate);
        List<PayrollDayCalculation> calculations = new ArrayList<>();
        List<String> issues = new ArrayList<>();

        Currency sourceCurrency = null;
        BigDecimal sourceGrossTotal = BigDecimal.ZERO;
        BigDecimal convertedGrossTotal = BigDecimal.ZERO;
        int totalMinutes = 0;
        int regularMinutes = 0;
        int weekendMinutes = 0;
        int doublePayMinutes = 0;
        int holidayMinutes = 0;
        int paidLeaveMinutes = 0;
        int unpaidMinutes = 0;

        for (WorkEntry entry : entries) {
            PayCategory category = resolveCategory(entry);
            List<String> explanations = new ArrayList<>();
            BigDecimal multiplier = resolveMultiplier(entry, category, explanations);
            explanations.add("Day type: " + entry.dayType());
            explanations.add("Pay category: " + category);
            explanations.add("Multiplier: " + multiplier.toPlainString());

            int minutes = entry.duration().totalMinutes();
            totalMinutes += minutes;
            switch (category) {
                case REGULAR, MANUAL_ADJUSTMENT -> regularMinutes += minutes;
                case WEEKEND -> weekendMinutes += minutes;
                case DOUBLE_PAY -> {
                    doublePayMinutes += minutes;
                    if (isWeekend(entry.workDate())) {
                        weekendMinutes += minutes;
                    }
                }
                case HOLIDAY -> holidayMinutes += minutes;
                case PAID_LEAVE -> paidLeaveMinutes += minutes;
                case UNPAID -> unpaidMinutes += minutes;
            }

            BigDecimal hourlyRate = BigDecimal.ZERO;
            Currency entryCurrency = displayCurrency;
            BigDecimal sourceAmount = zero(displayCurrency, moneyScale, roundingMode);
            BigDecimal convertedAmount = zero(displayCurrency, moneyScale, roundingMode);
            BigDecimal conversionRate = BigDecimal.ONE;

            if (category == PayCategory.UNPAID || minutes == 0) {
                explanations.add("No pay generated for unpaid or zero-duration entry.");
            } else {
                var rate = ratePeriodRepository.findApplicableRate(entry.workDate());
                if (rate.isEmpty()) {
                    issues.add("Missing hourly rate for " + entry.workDate() + ".");
                    explanations.add("Missing hourly rate; amount calculated as zero until a rate is configured.");
                } else {
                    RatePeriod period = rate.get();
                    hourlyRate = period.hourlyRate();
                    entryCurrency = period.currency();
                    if (sourceCurrency == null) {
                        sourceCurrency = entryCurrency;
                    } else if (!sourceCurrency.equals(entryCurrency)) {
                        issues.add("Multiple source currencies found in selected period. Source gross total uses the first source currency label.");
                    }
                    sourceAmount = calculateSourceAmount(minutes, hourlyRate, multiplier, entryCurrency, moneyScale, roundingMode);
                    sourceGrossTotal = sourceGrossTotal.add(sourceAmount);
                    explanations.add("Hourly rate " + entryCurrency.getCurrencyCode() + " " + hourlyRate.toPlainString() + " effective " + period.displayRange() + ".");

                    if (entryCurrency.equals(displayCurrency)) {
                        convertedAmount = sourceAmount.setScale(scale(displayCurrency, moneyScale), roundingMode);
                        explanations.add("No currency conversion needed.");
                    } else {
                        var conversion = currencyRateRepository.findApplicableRate(entryCurrency, displayCurrency, entry.workDate());
                        if (conversion.isEmpty()) {
                            issues.add("Missing conversion rate " + entryCurrency.getCurrencyCode() + " -> " + displayCurrency.getCurrencyCode() + " for " + entry.workDate() + ".");
                            explanations.add("Missing conversion rate; converted amount is zero until conversion is configured.");
                        } else {
                            CurrencyConversionRate conversionRecord = conversion.get();
                            conversionRate = conversionRecord.conversionRate();
                            convertedAmount = sourceAmount.multiply(conversionRate).setScale(scale(displayCurrency, moneyScale), roundingMode);
                            explanations.add("Converted using " + entryCurrency.getCurrencyCode() + " -> " + displayCurrency.getCurrencyCode() + " rate " + conversionRate.toPlainString() + " effective " + conversionRecord.effectiveFrom() + ".");
                        }
                    }
                }
            }

            convertedGrossTotal = convertedGrossTotal.add(convertedAmount);
            calculations.add(new PayrollDayCalculation(entry.workDate(), entry.dayType(), entry.duration(), category, multiplier, hourlyRate, entryCurrency, sourceAmount, displayCurrency, convertedAmount, conversionRate, entry.tags(), List.copyOf(explanations)));
        }

        Currency summarySourceCurrency = sourceCurrency == null ? displayCurrency : sourceCurrency;
        BigDecimal normalizedSourceTotal = sourceGrossTotal.setScale(scale(summarySourceCurrency, moneyScale), roundingMode);
        BigDecimal normalizedConvertedTotal = convertedGrossTotal.setScale(scale(displayCurrency, moneyScale), roundingMode);
        UserSettings settings = loadSettings();
        int expectedMinutesPerWorkDay = activeExpectedMinutesPerWorkDay(settings);
        ExpectedHoursCalculator expectedCalculator = new ExpectedHoursCalculator(expectedMinutesPerWorkDay);
        WorkDuration worked = WorkDuration.ofMinutes(totalMinutes);
        WorkDuration expectedHours = expectedCalculator.expectedForRange(startDate, endDate);
        BigDecimal expectedConvertedTotal = calculateExpectedConvertedGrossTotal(startDate, endDate, displayCurrency, moneyScale, roundingMode, issues)
                .setScale(scale(displayCurrency, moneyScale), roundingMode);
        BigDecimal payVariance = normalizedConvertedTotal.subtract(expectedConvertedTotal).setScale(scale(displayCurrency, moneyScale), roundingMode);
        String payVarianceLabel = payVariance.signum() == 0
                ? "On target " + displayCurrency.getCurrencyCode() + " 0"
                : (payVariance.signum() > 0 ? "Over " : "Less ") + displayCurrency.getCurrencyCode() + " " + payVariance.abs().toPlainString();

        PayrollReportSummary summary = new PayrollReportSummary(
                worked,
                expectedHours,
                expectedCalculator.varianceLabel(worked, expectedHours),
                WorkDuration.ofMinutes(regularMinutes),
                WorkDuration.ofMinutes(weekendMinutes),
                WorkDuration.ofMinutes(doublePayMinutes),
                WorkDuration.ofMinutes(holidayMinutes),
                WorkDuration.ofMinutes(paidLeaveMinutes),
                WorkDuration.ofMinutes(unpaidMinutes),
                normalizedSourceTotal,
                summarySourceCurrency,
                normalizedConvertedTotal,
                expectedConvertedTotal,
                payVariance,
                payVarianceLabel,
                displayCurrency,
                normalizedConvertedTotal.subtract(convertedGrossTotal).setScale(scale(displayCurrency, moneyScale), roundingMode),
                calculations.size(),
                new LinkedHashSet<>(issues).size()
        );
        return new PayrollReport(startDate, endDate, summary, List.copyOf(calculations), List.copyOf(new LinkedHashSet<>(issues)));
    }

    private BigDecimal calculateExpectedConvertedGrossTotal(LocalDate startDate, LocalDate endDate, Currency displayCurrency, int moneyScale, RoundingMode roundingMode, List<String> issues) {
        UserSettings settings = loadSettings();
        int expectedMinutesPerWorkDay = activeExpectedMinutesPerWorkDay(settings);
        BigDecimal total = BigDecimal.ZERO;
        for (LocalDate date = startDate; !date.isAfter(endDate); date = date.plusDays(1)) {
            if (isWeekend(date) || expectedMinutesPerWorkDay == 0) {
                continue;
            }
            var rate = ratePeriodRepository.findApplicableRate(date);
            if (rate.isEmpty()) {
                issues.add("Missing hourly rate for expected pay on " + date + ".");
                continue;
            }
            RatePeriod period = rate.get();
            BigDecimal source = calculateSourceAmount(expectedMinutesPerWorkDay, period.hourlyRate(), ONE, period.currency(), moneyScale, roundingMode);
            if (period.currency().equals(displayCurrency)) {
                total = total.add(source.setScale(scale(displayCurrency, moneyScale), roundingMode));
                continue;
            }
            var conversion = currencyRateRepository.findApplicableRate(period.currency(), displayCurrency, date);
            if (conversion.isEmpty()) {
                issues.add("Missing conversion rate for expected pay " + period.currency().getCurrencyCode() + " -> " + displayCurrency.getCurrencyCode() + " on " + date + ".");
                continue;
            }
            total = total.add(source.multiply(conversion.get().conversionRate()).setScale(scale(displayCurrency, moneyScale), roundingMode));
        }
        return total;
    }


    private int activeExpectedMinutesPerWorkDay(UserSettings settings) {
        if (profileRepository != null) {
            try {
                return profileRepository.findById(settings.currentProfileId())
                        .map(Profile::expectedWorkMinutesPerDay)
                        .orElse(settings.expectedWorkMinutesPerDay());
            } catch (Exception ignored) {
                return settings.expectedWorkMinutesPerDay();
            }
        }
        return settings.expectedWorkMinutesPerDay();
    }

    private UserSettings loadSettings() {
        if (userSettingsRepository == null) {
            return UserSettings.defaults();
        }
        try {
            return userSettingsRepository.load();
        } catch (Exception ignored) {
            return UserSettings.defaults();
        }
    }

    private PayCategory resolveCategory(WorkEntry entry) {
        if (entry.tags().stream().anyMatch(tag -> tag.equalsIgnoreCase("Double Pay"))) {
            return PayCategory.DOUBLE_PAY;
        }
        if (entry.dayType() == DayType.WEEKEND_OFF || entry.dayType() == DayType.UNPAID_HOLIDAY) {
            return PayCategory.UNPAID;
        }
        if (entry.dayType() == DayType.WEEKEND_WORKED || isWeekend(entry.workDate())) {
            return PayCategory.WEEKEND;
        }
        if (entry.dayType() == DayType.PAID_HOLIDAY) {
            return PayCategory.HOLIDAY;
        }
        if (Set.of(DayType.SICK_LEAVE, DayType.FATHERHOOD_LEAVE, DayType.GIFT_DAY_OFF).contains(entry.dayType())) {
            return PayCategory.PAID_LEAVE;
        }
        if (entry.dayType() == DayType.MANUAL_ADJUSTMENT) {
            return PayCategory.MANUAL_ADJUSTMENT;
        }
        return PayCategory.REGULAR;
    }

    private BigDecimal resolveMultiplier(WorkEntry entry, PayCategory category, List<String> explanations) {
        if (category == PayCategory.DOUBLE_PAY) {
            return TWO;
        }

        BigDecimal configuredMultiplier = highestConfiguredMultiplier(entry);
        if (configuredMultiplier != null) {
            explanations.add("Managed tag multiplier applied: " + configuredMultiplier.toPlainString());
            return configuredMultiplier;
        }

        if (entry.tags().stream().anyMatch(tag -> tag.equalsIgnoreCase("Half Pay"))) {
            return BigDecimal.valueOf(0.5).setScale(2, configuredRoundingMode());
        }
        return ONE;
    }

    private BigDecimal highestConfiguredMultiplier(WorkEntry entry) {
        if (workTagRepository == null || entry.tags().isEmpty()) {
            return null;
        }
        BigDecimal highest = null;
        for (String tagName : entry.tags()) {
            var configuredTag = workTagRepository.findActiveByName(tagName);
            if (configuredTag.isEmpty()) {
                continue;
            }
            BigDecimal candidate = configuredTag.get().payMultiplier();
            if (highest == null || candidate.compareTo(highest) > 0) {
                highest = candidate;
            }
        }
        return highest;
    }

    private BigDecimal calculateSourceAmount(int minutes, BigDecimal hourlyRate, BigDecimal multiplier, Currency currency, int moneyScale, RoundingMode roundingMode) {
        BigDecimal hours = BigDecimal.valueOf(minutes).divide(SIXTY, 8, roundingMode);
        return hourlyRate.multiply(hours).multiply(multiplier).setScale(scale(currency, moneyScale), roundingMode);
    }

    private BigDecimal zero(Currency currency, int moneyScale, RoundingMode roundingMode) {
        return BigDecimal.ZERO.setScale(scale(currency, moneyScale), roundingMode);
    }

    private int scale(Currency currency, int configuredScale) {
        return Math.max(configuredScale, currency.getDefaultFractionDigits());
    }

    private int configuredMoneyScale() {
        if (userSettingsRepository == null) {
            return 2;
        }
        try {
            return userSettingsRepository.load().moneyScale();
        } catch (Exception ignored) {
            return 2;
        }
    }

    private RoundingMode configuredRoundingMode() {
        if (userSettingsRepository == null) {
            return RoundingMode.HALF_UP;
        }
        try {
            return RoundingMode.valueOf(userSettingsRepository.load().roundingModeName());
        } catch (Exception ignored) {
            return RoundingMode.HALF_UP;
        }
    }

    private boolean isWeekend(LocalDate date) {
        DayOfWeek dayOfWeek = date.getDayOfWeek();
        return dayOfWeek == DayOfWeek.SATURDAY || dayOfWeek == DayOfWeek.SUNDAY;
    }
}
