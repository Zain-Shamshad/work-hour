package com.workhour.domain.payroll;

import com.workhour.domain.model.DayType;
import com.workhour.domain.value.WorkDuration;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Currency;
import java.util.List;
import java.util.Set;

public record PayrollDayCalculation(
        LocalDate workDate,
        DayType dayType,
        WorkDuration duration,
        PayCategory payCategory,
        BigDecimal multiplier,
        BigDecimal hourlyRate,
        Currency sourceCurrency,
        BigDecimal sourceAmount,
        Currency displayCurrency,
        BigDecimal convertedAmount,
        BigDecimal conversionRate,
        Set<String> tags,
        List<String> explanations
) {
    public String sourceAmountText() { return sourceCurrency.getCurrencyCode() + " " + sourceAmount.toPlainString(); }
    public String convertedAmountText() { return displayCurrency.getCurrencyCode() + " " + convertedAmount.toPlainString(); }
}
