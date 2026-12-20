package com.example.englishvocabularyapp.ui.user;

import android.graphics.Typeface;
import android.widget.LinearLayout;
import android.widget.TextView;
import com.example.englishvocabularyapp.R;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.LinkedHashMap;
import java.util.Map;

final class SangExamReview {
    private static final String OLD_ANSWER = "\nBạn chọn: ";
    private static final String OLD_CORRECTION = "\nĐáp án: ";
    private static final String OLD_UNANSWERED = "Chưa trả lời";

    final String question;
    final String instruction;
    final String answer;
    final String correctAnswer;
    final boolean correct;

    SangExamReview(String question, String instruction, String answer, String correctAnswer, boolean correct) {
        this.question = question;
        this.instruction = instruction;
        this.answer = answer;
        this.correctAnswer = correctAnswer;
        this.correct = correct;
    }

    JSONObject toJson() {
        Map<String, Object> fields = new LinkedHashMap<>();
        fields.put("question", question);
        fields.put("instruction", instruction);
        fields.put("answer", answer);
        fields.put("correctAnswer", correctAnswer);
        fields.put("correct", correct);
        return new JSONObject(fields);
    }

    static SangExamReview fromLegacy(String text) {
        int numberEnd = text.indexOf(". ");
        int start = numberEnd >= 0 ? numberEnd + 2 : 0;
        int statusEnd = text.indexOf(" · ", start);
        int answerStart = text.indexOf(OLD_ANSWER, start);
        int correctionStart = text.lastIndexOf(OLD_CORRECTION);
        if (statusEnd < start || answerStart < statusEnd || correctionStart <= answerStart) {
            return new SangExamReview(text, "", "", "", false);
        }
        String answer = text.substring(answerStart + OLD_ANSWER.length(), correctionStart);
        if (OLD_UNANSWERED.equals(answer)) answer = "";
        return new SangExamReview(text.substring(statusEnd + 3, answerStart), "", answer,
                text.substring(correctionStart + OLD_CORRECTION.length()),
                "Đúng".equals(text.substring(start, statusEnd)));
    }

    private static SangExamReview fromJson(Object value) {
        if (value instanceof JSONObject) {
            JSONObject row = (JSONObject) value;
            return new SangExamReview(row.optString("question"), row.optString("instruction"),
                    row.optString("answer"), row.optString("correctAnswer"), row.optBoolean("correct"));
        }
        return value instanceof String ? fromLegacy((String) value) : null;
    }

    static void render(SangActivity screen, JSONArray rows) {
        if (rows == null) return;
        for (int i = 0; i < rows.length(); i++) {
            SangExamReview item = fromJson(rows.opt(i));
            if (item != null) item.render(screen, i + 1);
        }
    }

    private void render(SangActivity screen, int number) {
        boolean skipped = answer.trim().isEmpty();
        int accent = correct ? R.color.secondary : R.color.error;
        LinearLayout card = screen.section(screen.getString(R.string.sang_review_question_number, number),
                correct ? R.color.secondary_light : R.color.rose);
        int status = correct ? R.string.sang_review_right
                : skipped ? R.string.sang_review_skipped : R.string.sang_review_wrong;
        screen.badge(card, screen.getString(status), correct ? R.drawable.bg_mint : R.drawable.bg_pill_error, accent);
        if (!instruction.isEmpty()) screen.text(card, instruction);
        field(screen, card, R.string.sang_review_prompt, question, R.color.text_primary);
        field(screen, card, R.string.sang_review_your_answer,
                skipped ? screen.getString(R.string.sang_review_no_answer) : answer, accent);
        if (!correctAnswer.isEmpty()) {
            field(screen, card, R.string.sang_review_correct_answer, correctAnswer, R.color.secondary);
        }
    }

    private static void field(SangActivity screen, LinearLayout card, int label, String value, int color) {
        TextView caption = screen.text(card, screen.getString(label));
        caption.setTextSize(13);
        caption.setTypeface(null, Typeface.BOLD);
        caption.setPadding(0, screen.dp(12), 0, 0);
        TextView content = screen.text(card, value);
        content.setTextColor(screen.getColor(color));
        content.setTypeface(null, Typeface.BOLD);
        content.setPadding(0, screen.dp(3), 0, screen.dp(3));
    }
}
