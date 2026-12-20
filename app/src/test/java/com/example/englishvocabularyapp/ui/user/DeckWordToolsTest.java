package com.example.englishvocabularyapp.ui.user;

import org.junit.Test;
import static org.junit.Assert.*;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public class DeckWordToolsTest {
    private VocabularyStore.Word word(String english, String meaning) {
        return new VocabularyStore.Word("Personal", english, meaning, "IPA", "n", "Example", "Translation");
    }

    @Test public void copySkipsNormalizedDuplicatesButKeepsDifferentMeanings() {
        VocabularyStore.Word saved = word("ice cream", "food");
        VocabularyStore.Word duplicate = word(" ICE   CREAM ", " FOOD ");
        VocabularyStore.Word different = word("ice cream", "dessert");
        // Different meaning must have its own ID, as personal words do in the store.
        VocabularyStore.Word custom = new VocabularyStore.Word("custom-id", "Personal",
                different.english, different.meaning, different.ipa, different.partOfSpeech,
                different.exampleEn, different.exampleVi);
        List<VocabularyStore.Word> target = Collections.singletonList(saved);
        List<VocabularyStore.Word> added = DeckWordTools.additions(target, Arrays.asList(duplicate, custom, custom));
        assertEquals(1, added.size());
        assertSame(custom, added.get(0));
        assertEquals("IPA", added.get(0).ipa);
        assertEquals(1, target.size());
    }

    @Test public void copyIntoEmptyDeckRetainsOriginalObjectsAndFields() {
        VocabularyStore.Word original = word("book", "reading");
        List<VocabularyStore.Word> source = Collections.singletonList(original);
        List<VocabularyStore.Word> added = DeckWordTools.additions(Collections.emptyList(), source);
        assertSame(original, added.get(0));
        assertEquals("Example", added.get(0).exampleEn);
        assertEquals(1, source.size());
    }

    @Test public void dueSortOrdersOverdueTodayFutureThenUnscheduledWithoutChangingSource() {
        VocabularyStore.Word unscheduled = word("new", "new");
        VocabularyStore.Word future = word("future", "future");
        VocabularyStore.Word today = word("today", "today");
        VocabularyStore.Word overdue = word("overdue", "overdue");
        List<VocabularyStore.Word> source = Arrays.asList(unscheduled, future, today, overdue);
        List<VocabularyStore.Word> sorted = DeckWordTools.byDue(source, word ->
                word == unscheduled ? Long.MAX_VALUE : word == future ? 20 : word == today ? 10 : 1);
        assertEquals(Arrays.asList(overdue, today, future, unscheduled), sorted);
        assertSame(unscheduled, source.get(0));
    }
}
