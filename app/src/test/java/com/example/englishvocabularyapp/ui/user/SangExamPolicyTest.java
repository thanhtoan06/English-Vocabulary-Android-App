package com.example.englishvocabularyapp.ui.user;

import org.junit.Test;
import java.util.List;
import java.util.Random;
import static org.junit.Assert.*;

public class SangExamPolicyTest {
    @Test public void randomCheckMixesOnlyMultipleChoiceAndWriting() {
        for (int count : new int[]{2, 10, 20, 30, 40}) {
            List<Integer> types = SangExamPolicy.randomCheckTypes(count, new Random(7));
            assertEquals(count, types.size());
            assertEquals(count / 2, types.stream().filter(type -> type == SangExamPolicy.WRITE_WORD).count());
            assertTrue(types.stream().allMatch(type -> type == SangExamPolicy.CHOICE_EN_VI
                    || type == SangExamPolicy.CHOICE_VI_EN || type == SangExamPolicy.WRITE_WORD));
        }
        assertNotEquals(SangExamPolicy.randomCheckTypes(40, new Random(7)),
                SangExamPolicy.randomCheckTypes(40, new Random(19)));
    }

    @Test public void timeFollowsQuestionBands() {
        assertEquals(0, SangExamPolicy.minutesFor(0));
        assertEquals(5, SangExamPolicy.minutesFor(1));
        assertEquals(5, SangExamPolicy.minutesFor(10));
        assertEquals(10, SangExamPolicy.minutesFor(11));
        assertEquals(10, SangExamPolicy.minutesFor(20));
        assertEquals(20, SangExamPolicy.minutesFor(30));
        assertEquals(30, SangExamPolicy.minutesFor(40));
        assertEquals(40, SangExamPolicy.minutesFor(41));
    }

    @Test public void celebratesAtEightyPercentWithoutTreatingItAsPassing() {
        assertFalse(SangExamPolicy.celebrates(0, 0));
        assertFalse(SangExamPolicy.celebrates(31, 40));
        assertTrue(SangExamPolicy.celebrates(32, 40));
        assertTrue(SangExamPolicy.celebrates(40, 40));
    }
}
