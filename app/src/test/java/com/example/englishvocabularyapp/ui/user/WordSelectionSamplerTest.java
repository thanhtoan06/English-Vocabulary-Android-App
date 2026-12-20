package com.example.englishvocabularyapp.ui.user;

import org.junit.Test;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import static org.junit.Assert.*;

public class WordSelectionSamplerTest {
    @Test public void fillsOnlyTwentyMissingSlotsInThirtyQuestionExam() {
        List<String> deck = new ArrayList<>();
        for (int i = 0; i < 50; i++) deck.add("word-" + i);
        Set<String> existing = new HashSet<>(deck.subList(0, 10));
        List<String> sampled = WordSelectionSampler.pick(deck, item -> item, existing,
                30 - existing.size(), new Random(24));
        assertEquals(20, sampled.size());
        assertEquals(20, new HashSet<>(sampled).size());
        assertTrue(Collections.disjoint(existing, sampled));
        assertEquals(10, existing.size());
        assertEquals(50, deck.size());
    }

    @Test public void handlesDuplicateIdsAndADeckSmallerThanTheRemainingQuota() {
        List<String> deck = Arrays.asList("first", "second", "second", "third");
        assertEquals(new HashSet<>(Arrays.asList("second", "third")),
                new HashSet<>(WordSelectionSampler.pick(deck, item -> item,
                        Collections.singleton("first"), 20, new Random(24))));
        assertTrue(WordSelectionSampler.pick(deck, item -> item,
                Collections.emptySet(), 0, new Random(24)).isEmpty());
    }
}
