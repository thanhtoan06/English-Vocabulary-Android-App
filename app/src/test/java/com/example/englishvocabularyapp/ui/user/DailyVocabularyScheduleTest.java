package com.example.englishvocabularyapp.ui.user;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.ArrayList;
import java.util.List;

public class DailyVocabularyScheduleTest {
    @Test
    public void selectsTenWordBatchesAndWrapsByCalendarDay() {
        List<Integer> words = new ArrayList<>();
        for (int word = 0; word < 25; word++) words.add(word);

        assertEquals(1, DailyVocabularySchedule.dayIndex(words.size(), 4));
        assertEquals(words.subList(10, 20), DailyVocabularySchedule.wordsForDay(words, 1));
        assertEquals(words.subList(20, 25), DailyVocabularySchedule.wordsForDay(words, 2));
        assertEquals(words.subList(0, 10), DailyVocabularySchedule.wordsForDay(words, 3));
    }

    @Test
    public void emptyCatalogProducesNoWords() {
        assertEquals(0, DailyVocabularySchedule.dayIndex(0, 123));
        assertTrue(DailyVocabularySchedule.wordsForDay(new ArrayList<>(), 0).isEmpty());
    }
}
