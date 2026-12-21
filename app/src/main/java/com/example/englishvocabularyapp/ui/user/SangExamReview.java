package com.example.englishvocabularyapp.ui.user;

import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.example.englishvocabularyapp.R;
import com.google.android.material.card.MaterialCardView;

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
        int accent = correct ? 0xFF087960 : skipped ? 0xFF66748D : 0xFFBC3045;
        int pillBg = correct ? 0xFFE8F7F2 : skipped ? 0xFFF1F4F9 : 0xFFFFE9EF;
        int pillStroke = correct ? 0xFFC6E8DC : skipped ? 0xFFE2E8F4 : 0xFFF5CBD2;

        MaterialCardView card = new MaterialCardView(screen);
        card.setCardBackgroundColor(screen.getColor(R.color.surface));
        card.setStrokeColor(correct ? 0xFFCFEAE0 : skipped ? 0xFFE2E8F4 : 0xFFF4D3D9);
        card.setStrokeWidth(screen.dp(1));
        card.setRadius(screen.dp(18));
        card.setCardElevation(0f);

        LinearLayout content = new LinearLayout(screen);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(screen.dp(15), screen.dp(14), screen.dp(15), screen.dp(14));

        LinearLayout header = new LinearLayout(screen);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);

        TextView qNumber = new TextView(screen);
        qNumber.setText(screen.getString(R.string.sang_review_question_number, number));
        qNumber.setTextSize(14.5f);
        qNumber.setTypeface(null, Typeface.BOLD);
        qNumber.setTextColor(screen.getColor(R.color.text_primary));
        header.addView(qNumber, new LinearLayout.LayoutParams(0, -2, 1));

        int status = correct ? R.string.sang_review_right
                : skipped ? R.string.sang_review_skipped : R.string.sang_review_wrong;
        TextView badge = new TextView(screen);
        badge.setText(screen.getString(status));
        badge.setTextSize(11.5f);
        badge.setTypeface(null, Typeface.BOLD);
        badge.setTextColor(accent);
        badge.setBackground(pill(screen, pillBg, pillStroke, 10));
        badge.setPadding(screen.dp(10), screen.dp(4), screen.dp(10), screen.dp(4));
        header.addView(badge, new LinearLayout.LayoutParams(-2, -2));
        content.addView(header, new LinearLayout.LayoutParams(-1, -2));

        if (!instruction.isEmpty()) {
            TextView inst = new TextView(screen);
            inst.setText(instruction);
            inst.setTextSize(12);
            inst.setTextColor(screen.getColor(R.color.text_secondary));
            LinearLayout.LayoutParams instParams = new LinearLayout.LayoutParams(-1, -2);
            instParams.topMargin = screen.dp(6);
            content.addView(inst, instParams);
        }

        TextView promptBox = new TextView(screen);
        promptBox.setText(question);
        promptBox.setTextSize(15);
        promptBox.setTypeface(null, Typeface.BOLD);
        promptBox.setTextColor(screen.getColor(R.color.text_primary));
        promptBox.setBackground(pill(screen, 0xFFF7F9FC, 0xFFE8EDF5, 12));
        promptBox.setPadding(screen.dp(12), screen.dp(10), screen.dp(12), screen.dp(10));
        LinearLayout.LayoutParams promptParams = new LinearLayout.LayoutParams(-1, -2);
        promptParams.topMargin = screen.dp(8);
        content.addView(promptBox, promptParams);

        addField(screen, content, screen.getString(R.string.sang_review_your_answer),
                skipped ? screen.getString(R.string.sang_review_no_answer) : answer, accent);

        if (!correct && !correctAnswer.isEmpty()) {
            addField(screen, content, screen.getString(R.string.sang_review_correct_answer),
                    correctAnswer, 0xFF087960);
        }

        card.addView(content, new ViewGroup.LayoutParams(-1, -2));
        LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(-1, -2);
        cardParams.bottomMargin = screen.dp(10);
        screen.body.addView(card, cardParams);
    }

    private static void addField(SangActivity screen, LinearLayout parent,
            String label, String value, int valueColor) {
        LinearLayout row = new LinearLayout(screen);
        row.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(-1, -2);
        rowParams.topMargin = screen.dp(10);

        TextView caption = new TextView(screen);
        caption.setText(label);
        caption.setTextSize(11.5f);
        caption.setTypeface(null, Typeface.BOLD);
        caption.setTextColor(screen.getColor(R.color.text_secondary));
        row.addView(caption, new LinearLayout.LayoutParams(-1, -2));

        TextView content = new TextView(screen);
        content.setText(value);
        content.setTextSize(14);
        content.setTypeface(null, Typeface.BOLD);
        content.setTextColor(valueColor);
        LinearLayout.LayoutParams contentParams = new LinearLayout.LayoutParams(-1, -2);
        contentParams.topMargin = screen.dp(2);
        row.addView(content, contentParams);

        parent.addView(row, rowParams);
    }

    private static GradientDrawable pill(SangActivity screen, int fill, int stroke, int radiusDp) {
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(fill);
        bg.setCornerRadius(screen.dp(radiusDp));
        bg.setStroke(screen.dp(1), stroke);
        return bg;
    }
}
