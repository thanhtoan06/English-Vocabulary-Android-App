package com.example.englishvocabularyapp.ui.user;

import org.junit.Test;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TimeZone;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class StreakManagerTest {
    private static final TimeZone ZONE = TimeZone.getTimeZone("Asia/Ho_Chi_Minh");

    @Test
    public void currentStreakIncludesYesterdayUntilTodayEnds() throws ParseException {
        Map<String, Double> minutes = new HashMap<>();
        minutes.put("2026-01-01", 10.0);
        minutes.put("2026-01-02", 10.0);
        Set<String> metDates = new HashSet<>();
        metDates.add("2026-01-01");
        metDates.add("2026-01-02");

        StreakManager.Result result = StreakManager.calculate(
                minutes, metDates, 10, time("2026-01-03"));

        assertEquals(2, result.currentStreak);
        assertEquals(2, result.longestStreak);
        assertFalse(result.todayCompleted);
    }

    @Test
    public void invalidAndFutureDatesDoNotAffectStreaks() throws ParseException {
        Map<String, Double> minutes = new HashMap<>();
        minutes.put("2026-01-01", 10.0);
        minutes.put("2026-01-02", 10.0);
        minutes.put("2026-02-31", 10.0);
        minutes.put("2026-01-04", 10.0);
        Set<String> metDates = new HashSet<>();
        metDates.add("2026-01-01");
        metDates.add("2026-01-02");
        metDates.add("2026-01-02-extra");

        StreakManager.Result result = StreakManager.calculate(
                minutes, metDates, 10, time("2026-01-03"));

        assertEquals(2, result.currentStreak);
        assertEquals(2, result.longestStreak);
        assertFalse(result.completedDates.contains("2026-02-31"));
        assertFalse(result.completedDates.contains("2026-01-04"));
        assertFalse(result.completedDates.contains("2026-01-02-extra"));
    }

    @Test
    public void savedGoalCompletionCountsEvenWhenMinutesAreBelowCurrentGoal() throws ParseException {
        Set<String> metDates = new HashSet<>();
        metDates.add("2026-01-02");

        StreakManager.Result result = StreakManager.calculate(
                new HashMap<>(), metDates, 20, time("2026-01-03"));

        assertEquals(1, result.currentStreak);
        assertTrue(result.completedDates.contains("2026-01-02"));
    }

    @Test
    public void changingGoalDoesNotRecalculatePastDates() throws ParseException {
        Map<String, Double> minutes = new HashMap<>();
        minutes.put("2026-01-02", 10.0);

        StreakManager.Result result = StreakManager.calculate(
                minutes, new HashSet<>(), 20, time("2026-01-03"));

        assertEquals(0, result.currentStreak);
        assertEquals(0, result.longestStreak);
    }

    @Test
    public void currentDayCountsWhenItMeetsTheCurrentGoal() throws ParseException {
        Map<String, Double> minutes = new HashMap<>();
        minutes.put("2026-01-03", 20.0);

        StreakManager.Result result = StreakManager.calculate(
                minutes, new HashSet<>(), 20, time("2026-01-03"));

        assertEquals(1, result.currentStreak);
        assertTrue(result.todayCompleted);
    }

    private long time(String date) throws ParseException {
        SimpleDateFormat format = new SimpleDateFormat("yyyy-MM-dd", Locale.ROOT);
        format.setTimeZone(ZONE);
        return format.parse(date).getTime() + 12 * 60 * 60 * 1000L;
    }
}
