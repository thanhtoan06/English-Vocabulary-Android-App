package com.example.englishvocabularyapp.ui.user;

import org.junit.Test;
import static org.junit.Assert.*;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class FlashcardSessionSelectionTest {
    @Test public void limitsToTenAndPreservesOrderWithoutMutatingSource() {
        List<Integer> source = new ArrayList<>();
        for (int i = 0; i < 25; i++) source.add(i);
        List<Integer> session = FlashcardSessionSelection.first(source, 10);
        assertEquals(10, session.size());
        assertEquals(Integer.valueOf(0), session.get(0));
        assertEquals(Integer.valueOf(9), session.get(9));
        source.clear();
        assertEquals(10, session.size());
    }

    @Test public void smallDeckDoesNotExceedAvailableCards() {
        assertEquals(Arrays.asList("a", "b"),
                FlashcardSessionSelection.first(Arrays.asList("a", "b"), 20));
    }

    @Test(expected = IllegalArgumentException.class)
    public void rejectsZeroCardSession() {
        FlashcardSessionSelection.first(Arrays.asList("a"), 0);
    }
}
