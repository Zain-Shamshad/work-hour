package com.workhour.infrastructure.importer;

import java.time.Month;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class MonthNameResolver {

    private static final Pattern TOKEN_PATTERN = Pattern.compile("[A-Za-z]{3,9}");

    private static final Map<String, Month> MONTHS = Map.ofEntries(
            Map.entry("jan", Month.JANUARY),
            Map.entry("january", Month.JANUARY),
            Map.entry("feb", Month.FEBRUARY),
            Map.entry("february", Month.FEBRUARY),
            Map.entry("mar", Month.MARCH),
            Map.entry("march", Month.MARCH),
            Map.entry("apr", Month.APRIL),
            Map.entry("april", Month.APRIL),
            Map.entry("may", Month.MAY),
            Map.entry("jun", Month.JUNE),
            Map.entry("june", Month.JUNE),
            Map.entry("jul", Month.JULY),
            Map.entry("july", Month.JULY),
            Map.entry("aug", Month.AUGUST),
            Map.entry("august", Month.AUGUST),
            Map.entry("sep", Month.SEPTEMBER),
            Map.entry("sept", Month.SEPTEMBER),
            Map.entry("september", Month.SEPTEMBER),
            Map.entry("oct", Month.OCTOBER),
            Map.entry("october", Month.OCTOBER),
            Map.entry("nov", Month.NOVEMBER),
            Map.entry("november", Month.NOVEMBER),
            Map.entry("dec", Month.DECEMBER),
            Map.entry("december", Month.DECEMBER)
    );

    Optional<Month> firstMonthNameIn(String rawValue) {
        if (rawValue == null || rawValue.isBlank()) {
            return Optional.empty();
        }

        Matcher matcher = TOKEN_PATTERN.matcher(rawValue);
        while (matcher.find()) {
            String token = matcher.group().toLowerCase(Locale.ROOT);
            Month month = MONTHS.get(token);
            if (month != null) {
                return Optional.of(month);
            }
        }

        return Optional.empty();
    }
}
