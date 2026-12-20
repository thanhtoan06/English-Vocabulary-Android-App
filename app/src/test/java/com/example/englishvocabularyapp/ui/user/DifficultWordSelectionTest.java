package com.example.englishvocabularyapp.ui.user;

import org.junit.Test;
import static org.junit.Assert.*;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class DifficultWordSelectionTest {
    @Test public void includesForgotAndHardButExcludesNewAndRemembered() {
        List<Integer> source = Arrays.asList(0, 1, 3, 7, 99);
        assertEquals(Arrays.asList(1, 3), DifficultWordSelection.select(source, rating -> rating));
        assertEquals(5, source.size());
    }

    @Test public void reevaluationRemovesRememberedWordAndHonorsSourceScope() {
        Map<String, Long> ratings = new HashMap<>();
        ratings.put("a", 1L);
        ratings.put("b", 3L);
        assertEquals(Arrays.asList("a"), DifficultWordSelection.select(
                Arrays.asList("a"), ratings::get));
        ratings.put("a", 7L);
        assertEquals(Arrays.asList("b"), DifficultWordSelection.select(
                Arrays.asList("a", "b"), ratings::get));
    }
}
