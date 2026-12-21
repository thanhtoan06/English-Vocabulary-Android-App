package com.example.englishvocabularyapp.ui.user;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

final class DailyVocabularySchedule {
    private static final int WORDS_PER_DAY = 10;

    private DailyVocabularySchedule() {}

    static int dayIndex(int wordCount, long calendarDay) {
        int cycleLength = (wordCount + WORDS_PER_DAY - 1) / WORDS_PER_DAY;
        // The (long, int) overload is only available from API 31.
        return cycleLength == 0 ? 0 : (int) Math.floorMod(calendarDay, (long) cycleLength);
    }

    static <T> List<T> wordsForDay(List<T> orderedWords, int dayIndex) {
        if (orderedWords.isEmpty()) return Collections.emptyList();
        int cycleLength = (orderedWords.size() + WORDS_PER_DAY - 1) / WORDS_PER_DAY;
        int selectedDay = Math.floorMod(dayIndex, cycleLength);
        int start = selectedDay * WORDS_PER_DAY;
        return new ArrayList<>(orderedWords.subList(
                start, Math.min(start + WORDS_PER_DAY, orderedWords.size())));
    }
}
