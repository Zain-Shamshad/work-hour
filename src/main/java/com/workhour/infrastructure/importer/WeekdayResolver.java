package com.workhour.infrastructure.importer;

import java.time.DayOfWeek;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

final class WeekdayResolver {

    private static final Map<String, DayOfWeek> EXACT = Map.ofEntries(
            Map.entry("monday", DayOfWeek.MONDAY),
            Map.entry("mon", DayOfWeek.MONDAY),
            Map.entry("tuesday", DayOfWeek.TUESDAY),
            Map.entry("tue", DayOfWeek.TUESDAY),
            Map.entry("tues", DayOfWeek.TUESDAY),
            Map.entry("wednesday", DayOfWeek.WEDNESDAY),
            Map.entry("wed", DayOfWeek.WEDNESDAY),
            Map.entry("thursday", DayOfWeek.THURSDAY),
            Map.entry("thu", DayOfWeek.THURSDAY),
            Map.entry("thur", DayOfWeek.THURSDAY),
            Map.entry("thurs", DayOfWeek.THURSDAY),
            Map.entry("friday", DayOfWeek.FRIDAY),
            Map.entry("fri", DayOfWeek.FRIDAY),
            Map.entry("saturday", DayOfWeek.SATURDAY),
            Map.entry("sat", DayOfWeek.SATURDAY),
            Map.entry("sunday", DayOfWeek.SUNDAY),
            Map.entry("sun", DayOfWeek.SUNDAY),
            Map.entry("tuesady", DayOfWeek.TUESDAY)
    );

    private static final Map<DayOfWeek, String> DISPLAY = Map.of(
            DayOfWeek.MONDAY, "Monday",
            DayOfWeek.TUESDAY, "Tuesday",
            DayOfWeek.WEDNESDAY, "Wednesday",
            DayOfWeek.THURSDAY, "Thursday",
            DayOfWeek.FRIDAY, "Friday",
            DayOfWeek.SATURDAY, "Saturday",
            DayOfWeek.SUNDAY, "Sunday"
    );

    Optional<WeekdayMatch> resolve(String rawLabel) {
        if (rawLabel == null || rawLabel.isBlank()) {
            return Optional.empty();
        }

        String normalized = rawLabel.strip().toLowerCase(Locale.ROOT).replaceAll("[^a-z]", "");
        DayOfWeek exact = EXACT.get(normalized);
        if (exact != null) {
            String display = DISPLAY.get(exact);
            boolean corrected = !normalized.equals(display.toLowerCase(Locale.ROOT))
                    && !normalized.equals(display.substring(0, Math.min(3, display.length())).toLowerCase(Locale.ROOT));
            return Optional.of(new WeekdayMatch(exact, display, corrected));
        }

        int bestDistance = Integer.MAX_VALUE;
        DayOfWeek bestDay = null;
        for (Map.Entry<DayOfWeek, String> entry : DISPLAY.entrySet()) {
            int distance = levenshtein(normalized, entry.getValue().toLowerCase(Locale.ROOT));
            if (distance < bestDistance) {
                bestDistance = distance;
                bestDay = entry.getKey();
            }
        }

        if (bestDay != null && bestDistance <= 2) {
            return Optional.of(new WeekdayMatch(bestDay, DISPLAY.get(bestDay), true));
        }

        return Optional.empty();
    }

    private int levenshtein(String left, String right) {
        int[][] dp = new int[left.length() + 1][right.length() + 1];

        for (int i = 0; i <= left.length(); i++) {
            dp[i][0] = i;
        }
        for (int j = 0; j <= right.length(); j++) {
            dp[0][j] = j;
        }

        for (int i = 1; i <= left.length(); i++) {
            for (int j = 1; j <= right.length(); j++) {
                int cost = left.charAt(i - 1) == right.charAt(j - 1) ? 0 : 1;
                dp[i][j] = Math.min(
                        Math.min(dp[i - 1][j] + 1, dp[i][j - 1] + 1),
                        dp[i - 1][j - 1] + cost
                );
            }
        }

        return dp[left.length()][right.length()];
    }

    record WeekdayMatch(DayOfWeek dayOfWeek, String normalizedLabel, boolean corrected) {
    }
}
