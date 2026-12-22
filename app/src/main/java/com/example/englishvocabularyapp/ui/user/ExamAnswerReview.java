package com.example.englishvocabularyapp.ui.user;

import android.graphics.drawable.GradientDrawable;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.example.englishvocabularyapp.R;
import com.google.android.material.card.MaterialCardView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.LinkedHashMap;
import java.util.Map;

final class ExamAnswerReview {
    private static final String OLD_ANSWER = "\nBạn chọn: ";
    private static final String OLD_CORRECTION = "\nĐáp án: ";
    private static final String OLD_UNANSWERED = "Chưa trả lời";

    final String question;
    final String instruction;
    final String answer;
    final String correctAnswer;
    final boolean correct;

    ExamAnswerReview(String question, String instruction, String answer, String correctAnswer, boolean correct) {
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

    static ExamAnswerReview fromLegacy(String text) {
        int numberEnd = text.indexOf(". ");
        int start = numberEnd >= 0 ? numberEnd + 2 : 0;
        int statusEnd = text.indexOf(" · ", start);
        int answerStart = text.indexOf(OLD_ANSWER, start);
        int correctionStart = text.lastIndexOf(OLD_CORRECTION);
        if (statusEnd < start || answerStart < statusEnd || correctionStart <= answerStart) {
            return new ExamAnswerReview(text, "", "", "", false);
        }
        String answer = text.substring(answerStart + OLD_ANSWER.length(), correctionStart);
        if (OLD_UNANSWERED.equals(answer)) answer = "";
        return new ExamAnswerReview(text.substring(statusEnd + 3, answerStart), "", answer,
                text.substring(correctionStart + OLD_CORRECTION.length()),
                "Đúng".equals(text.substring(start, statusEnd)));
    }

    private static ExamAnswerReview fromJson(Object value) {
        if (value instanceof JSONObject) {
            JSONObject row = (JSONObject) value;
            return new ExamAnswerReview(row.optString("question"), row.optString("instruction"),
                    row.optString("answer"), row.optString("correctAnswer"), row.optBoolean("correct"));
        }
        return value instanceof String ? fromLegacy((String) value) : null;
    }

    static void render(LearningSectionActivity screen, JSONArray rows) {
        if (rows == null) return;
        for (int i = 0; i < rows.length(); i++) {
            ExamAnswerReview item = fromJson(rows.opt(i));
            if (item != null) item.render(screen, i + 1);
        }
    }

    private void render(LearningSectionActivity screen, int number) {
        boolean skipped = answer.trim().isEmpty();
        int accent = correct ? 0xFF087960 : skipped ? 0xFF66748D : 0xFFBC3045;
        int pillBg = correct ? 0xFFE8F7F2 : skipped ? 0xFFF1F4F9 : 0xFFFFE9EF;
        int pillStroke = correct ? 0xFFC6E8DC : skipped ? 0xFFE2E8F4 : 0xFFF5CBD2;

        MaterialCardView card = (MaterialCardView) screen.getLayoutInflater()
                .inflate(R.layout.item_exam_answer_review, screen.body, false);
        card.setRadius(screen.dp(18));
        card.setStrokeColor(correct ? 0xFFCFEAE0 : skipped ? 0xFFE2E8F4 : 0xFFF4D3D9);
        LinearLayout content = card.findViewById(R.id.reviewContent);
        TextView questionNumber = card.findViewById(R.id.reviewNumber);
        questionNumber.setText(screen.getString(R.string.exam_review_question_number, number));

        int status = correct ? R.string.exam_review_right
                : skipped ? R.string.exam_review_skipped : R.string.exam_review_wrong;
        TextView badge = card.findViewById(R.id.reviewStatus);
        badge.setText(screen.getString(status));
        badge.setTextColor(accent);
        badge.setBackground(pill(screen, pillBg, pillStroke, 10));

        TextView instructionView = card.findViewById(R.id.reviewInstruction);
        instructionView.setText(instruction);
        instructionView.setVisibility(instruction.isEmpty() ? android.view.View.GONE : android.view.View.VISIBLE);

        TextView promptBox = card.findViewById(R.id.reviewPrompt);
        promptBox.setText(question);
        promptBox.setBackground(pill(screen, 0xFFF7F9FC, 0xFFE8EDF5, 12));

        addField(screen, content, screen.getString(R.string.exam_review_your_answer),
                skipped ? screen.getString(R.string.exam_review_no_answer) : answer, accent);

        if (!correct && !correctAnswer.isEmpty()) {
            addField(screen, content, screen.getString(R.string.exam_review_correct_answer),
                    correctAnswer, 0xFF087960);
        }

        screen.body.addView(card);
    }

    private static void addField(LearningSectionActivity screen, LinearLayout parent,
            String label, String value, int valueColor) {
        LinearLayout row = (LinearLayout) screen.getLayoutInflater()
                .inflate(R.layout.item_exam_review_field, parent, false);
        TextView caption = row.findViewById(R.id.reviewFieldLabel);
        caption.setText(label);
        TextView content = row.findViewById(R.id.reviewFieldValue);
        content.setText(value);
        content.setTextColor(valueColor);
        parent.addView(row);
    }

    private static GradientDrawable pill(LearningSectionActivity screen, int fill, int stroke, int radiusDp) {
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(fill);
        bg.setCornerRadius(screen.dp(radiusDp));
        bg.setStroke(screen.dp(1), stroke);
        return bg;
    }
}
