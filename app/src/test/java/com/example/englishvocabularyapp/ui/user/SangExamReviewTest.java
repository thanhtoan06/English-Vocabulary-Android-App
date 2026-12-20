package com.example.englishvocabularyapp.ui.user;

import org.junit.Test;
import static org.junit.Assert.*;

public class SangExamReviewTest {
    @Test public void preservesMultilineQuestionAndAnswersFromOlderHistory() {
        SangExamReview review = SangExamReview.fromLegacy("12. Sai · Cat / Dog\nGhép với nghĩa"
                + "\nBạn chọn: chó\nmèo\nĐáp án: mèo\nchó");
        assertFalse(review.correct);
        assertEquals("Cat / Dog\nGhép với nghĩa", review.question);
        assertEquals("chó\nmèo", review.answer);
        assertEquals("mèo\nchó", review.correctAnswer);
    }

    @Test public void separatesCorrectAndUnansweredInOlderHistory() {
        SangExamReview correct = SangExamReview.fromLegacy("1. Đúng · apple\nBạn chọn: táo\nĐáp án: táo");
        assertTrue(correct.correct);
        assertEquals("táo", correct.answer);
        SangExamReview skipped = SangExamReview.fromLegacy("2. Sai · rice\nBạn chọn: Chưa trả lời\nĐáp án: cơm");
        assertFalse(skipped.correct);
        assertEquals("", skipped.answer);
        assertEquals("cơm", skipped.correctAnswer);
    }
}
