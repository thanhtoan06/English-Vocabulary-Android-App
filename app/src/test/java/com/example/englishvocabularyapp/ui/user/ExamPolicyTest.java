package com.example.englishvocabularyapp.ui.user;

import com.example.englishvocabularyapp.domain.exam.ExamPolicy;

import org.junit.Test;

import java.util.List;
import java.util.Random;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class ExamPolicyTest {
    @Test
    public void automaticDurationPreservesExistingBoundaries() {
        int[] counts = {0, 1, 10, 11, 20, 21, 30, 31, 40};
        int[] minutes = {0, 5, 5, 10, 10, 20, 20, 30, 30};
        for (int i = 0; i < counts.length; i++) {
            assertEquals(minutes[i], ExamPolicy.minutesFor(counts[i]));
        }
    }

    @Test
    public void passThresholdPreservesDefaultsAndMaximum() {
        assertTrue(ExamPolicy.passes(80, 0));
        assertFalse(ExamPolicy.passes(79, 0));
        assertTrue(ExamPolicy.passes(70, 70));
        assertFalse(ExamPolicy.passes(69, 70));
        assertTrue(ExamPolicy.passes(100, 150));
        assertFalse(ExamPolicy.passes(99, 150));
    }

    @Test
    public void celebrationStartsAtEightyPercentWithNonemptyExam() {
        assertFalse(ExamPolicy.celebrates(0, 0));
        assertFalse(ExamPolicy.celebrates(7, 10));
        assertTrue(ExamPolicy.celebrates(8, 10));
        assertTrue(ExamPolicy.celebrates(10, 10));
    }

    @Test
    public void randomExamPreservesQuestionCountAndSupportedTypes() {
        for (int count : new int[]{0, 1, 10, 20, 30, 40, 41}) {
            List<Integer> types = ExamPolicy.randomCheckTypes(count, new Random(42));
            assertEquals(count, types.size());
            int writing = 0;
            for (int type : types) {
                assertTrue(type >= ExamPolicy.CHOICE_EN_VI && type <= ExamPolicy.WRITE_WORD);
                if (type == ExamPolicy.WRITE_WORD) writing++;
            }
            assertTrue(writing >= count / 2 && writing <= (count + 1) / 2);
        }
    }

    @Test
    public void seededRandomSelectionRemainsReproducible() {
        assertEquals(ExamPolicy.randomCheckTypes(40, new Random(2026)),
                ExamPolicy.randomCheckTypes(40, new Random(2026)));
    }
}
