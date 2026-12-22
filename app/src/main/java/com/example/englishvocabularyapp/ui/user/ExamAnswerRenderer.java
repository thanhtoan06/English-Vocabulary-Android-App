package com.example.englishvocabularyapp.ui.user;

import android.view.View;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.TextView;
import com.example.englishvocabularyapp.R;
import com.google.android.material.button.MaterialButton;
import java.util.ArrayList;
import java.util.List;

final class ExamAnswerRenderer {
    private final VocabularyExamActivity activity;

    ExamAnswerRenderer(VocabularyExamActivity activity) {
        this.activity = activity;
    }

    void renderChoiceAnswers(LinearLayout parent, ExamQuestion question, int current, String[] answers) {
        String[] letters = {"A", "B", "C", "D", "E", "F"};
        List<LinearLayout> optionRows = new ArrayList<>();
        if (question.options == null) question.options = new ArrayList<>();
        for (int i = 0; i < question.options.size(); i++) {
            String label = question.options.get(i);
            String letter = i < letters.length ? letters[i] : String.valueOf(i + 1);

            LinearLayout row = new LinearLayout(activity);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(activity.dp(12), activity.dp(12), activity.dp(14), activity.dp(12));
            row.setClickable(true);
            row.setFocusable(true);
            row.setTag(label);

            TextView badge = new TextView(activity);
            badge.setText(letter);
            badge.setTextSize(13);
            badge.setTypeface(null, android.graphics.Typeface.BOLD);
            badge.setGravity(Gravity.CENTER);
            row.addView(badge, new LinearLayout.LayoutParams(activity.dp(32), activity.dp(32)));

            TextView text = new TextView(activity);
            text.setText(label);
            text.setTextSize(15);
            text.setTextColor(activity.getColor(R.color.text_primary));
            LinearLayout.LayoutParams textParams = new LinearLayout.LayoutParams(0, -2, 1);
            textParams.setMarginStart(activity.dp(12));
            row.addView(text, textParams);

            styleChoiceRow(row, badge, text, label.equals(answers[current]));
            optionRows.add(row);

            row.setOnClickListener(view -> {
                answers[current] = label;
                for (LinearLayout option : optionRows) {
                    TextView optionBadge = (TextView) option.getChildAt(0);
                    TextView optionLabel = (TextView) option.getChildAt(1);
                    styleChoiceRow(option, optionBadge, optionLabel, label.equals(option.getTag()));
                }
            });

            LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(-1, -2);
            if (i > 0) rowParams.topMargin = activity.dp(9);
            parent.addView(row, rowParams);
        }
    }

    private void styleChoiceRow(LinearLayout row, TextView badge, TextView text, boolean selected) {
        row.setBackground(activity.roundedRect(
                selected ? 0xFFEEF3FF : 0xFFF7F9FC,
                selected ? 0xFF3453C6 : 0xFFE2E8F4,
                14));
        badge.setBackground(activity.roundedRect(
                selected ? 0xFF3453C6 : 0xFFFFFFFF,
                selected ? 0xFF3453C6 : 0xFFD6DCE9,
                10));
        badge.setTextColor(selected ? 0xFFFFFFFF : 0xFF585F79);
        text.setTypeface(null, selected ? android.graphics.Typeface.BOLD : android.graphics.Typeface.NORMAL);
        text.setTextColor(selected ? 0xFF1E3A8A : 0xFF191D39);
    }

    void renderMatchAnswers(LinearLayout parent, ExamQuestion question, int current, String[] answers) {
        if (question.matchWords == null || question.matchWords.length != 2
                || question.options == null || question.options.size() < 2) {
            parent.findViewById(R.id.pairUnavailable).setVisibility(View.VISIBLE);
            return;
        }
        String[] selected = VocabularyExamActivity.matchSelections(answers[current]);
        int[] activeLeft = {-1};

        parent.findViewById(R.id.pairContent).setVisibility(View.VISIBLE);
        LinearLayout colLeft = parent.findViewById(R.id.pairWords);
        LinearLayout colRight = parent.findViewById(R.id.pairMeanings);
        colLeft.removeAllViews();
        colRight.removeAllViews();

        int pairCount = question.matchWords.length;
        int optionCount = question.options.size();
        LinearLayout[] leftCards = new LinearLayout[pairCount];
        TextView[] leftBadges = new TextView[pairCount];
        TextView[] leftTexts = new TextView[pairCount];
        LinearLayout[] rightCards = new LinearLayout[optionCount];
        TextView[] rightBadges = new TextView[optionCount];
        TextView[] rightTexts = new TextView[optionCount];

        int[] pairColors = {0xFF3453C6, 0xFF087960, 0xFFD97706, 0xFFBC3045};
        int[] pairBgs = {0xFFEEF3FF, 0xFFE8F7F2, 0xFFFFF5E1, 0xFFFFE9EF};

        MaterialButton clearBtn = parent.findViewById(R.id.clearPairs);
        clearBtn.setMinimumHeight(activity.dp(34));

        Runnable refreshMatch = () -> {
            boolean anyPaired = false;
            for (int i = 0; i < pairCount; i++) {
                boolean paired = !selected[i].isEmpty();
                if (paired) anyPaired = true;
                boolean isActive = activeLeft[0] == i;
                int color = pairColors[i % pairColors.length];
                int bg = pairBgs[i % pairBgs.length];
                if (isActive) {
                    leftCards[i].setBackground(activity.roundedRect(bg, color, 14));
                    leftBadges[i].setVisibility(View.VISIBLE);
                    leftBadges[i].setText(String.valueOf(i + 1));
                    leftBadges[i].setBackground(activity.roundedRect(color, 0, 999));
                    leftBadges[i].setTextColor(0xFFFFFFFF);
                    leftTexts[i].setTextColor(color);
                    leftTexts[i].setTypeface(null, android.graphics.Typeface.BOLD);
                } else if (paired) {
                    leftCards[i].setBackground(activity.roundedRect(bg, color, 14));
                    leftBadges[i].setVisibility(View.VISIBLE);
                    leftBadges[i].setText(String.valueOf(i + 1));
                    leftBadges[i].setBackground(activity.roundedRect(color, 0, 999));
                    leftBadges[i].setTextColor(0xFFFFFFFF);
                    leftTexts[i].setTextColor(0xFF191D39);
                    leftTexts[i].setTypeface(null, android.graphics.Typeface.BOLD);
                } else {
                    leftCards[i].setBackground(activity.roundedRect(0xFFF7F9FC, 0xFFE2E8F4, 14));
                    leftBadges[i].setVisibility(View.GONE);
                    leftTexts[i].setTextColor(0xFF191D39);
                    leftTexts[i].setTypeface(null, android.graphics.Typeface.BOLD);
                }
            }
            for (int j = 0; j < optionCount; j++) {
                String meaning = question.options.get(j);
                int matchedPair = -1;
                for (int i = 0; i < pairCount; i++) {
                    if (meaning.equals(selected[i])) {
                        matchedPair = i;
                        break;
                    }
                }
                if (matchedPair >= 0) {
                    int color = pairColors[matchedPair % pairColors.length];
                    int bg = pairBgs[matchedPair % pairBgs.length];
                    rightCards[j].setBackground(activity.roundedRect(bg, color, 14));
                    rightBadges[j].setVisibility(View.VISIBLE);
                    rightBadges[j].setText(String.valueOf(matchedPair + 1));
                    rightBadges[j].setBackground(activity.roundedRect(color, 0, 999));
                    rightBadges[j].setTextColor(0xFFFFFFFF);
                    rightTexts[j].setTextColor(0xFF191D39);
                    rightTexts[j].setTypeface(null, android.graphics.Typeface.BOLD);
                } else {
                    rightCards[j].setBackground(activity.roundedRect(0xFFF7F9FC, 0xFFE2E8F4, 14));
                    rightBadges[j].setVisibility(View.GONE);
                    rightTexts[j].setTextColor(0xFF191D39);
                    rightTexts[j].setTypeface(null, android.graphics.Typeface.NORMAL);
                }
            }
            clearBtn.setVisibility(anyPaired ? View.VISIBLE : View.GONE);
        };

        for (int i = 0; i < pairCount; i++) {
            final int wordIndex = i;
            LinearLayout card = matchCard(question.matchWords[i], 15, leftBadges, leftTexts, i);
            leftCards[i] = card;
            card.setOnClickListener(v -> {
                if (activeLeft[0] == wordIndex) {
                    activeLeft[0] = -1;
                } else {
                    activeLeft[0] = wordIndex;
                }
                refreshMatch.run();
            });
            LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(-1, -2);
            if (i > 0) cp.topMargin = activity.dp(8);
            colLeft.addView(card, cp);
        }

        for (int j = 0; j < optionCount; j++) {
            final String meaning = question.options.get(j);
            LinearLayout card = matchCard(meaning, 14, rightBadges, rightTexts, j);
            rightCards[j] = card;
            card.setOnClickListener(v -> {
                int target = activeLeft[0];
                if (target < 0) {
                    for (int k = 0; k < pairCount; k++) {
                        if (selected[k].isEmpty()) {
                            target = k;
                            break;
                        }
                    }
                }
                if (target < 0) return;
                for (int k = 0; k < pairCount; k++) {
                    if (k != target && meaning.equals(selected[k])) selected[k] = "";
                }
                selected[target] = meaning;
                answers[current] = selected[0].isEmpty() && selected[1].isEmpty()
                        ? null : selected[0] + "\n" + selected[1];
                activeLeft[0] = -1;
                refreshMatch.run();
            });
            LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(-1, -2);
            if (j > 0) cp.topMargin = activity.dp(8);
            colRight.addView(card, cp);
        }

        clearBtn.setOnClickListener(v -> {
            for (int k = 0; k < pairCount; k++) selected[k] = "";
            answers[current] = null;
            activeLeft[0] = -1;
            refreshMatch.run();
        });

        refreshMatch.run();
    }

    private LinearLayout matchCard(String value, int textSize, TextView[] badges, TextView[] labels, int index) {
        LinearLayout card = new LinearLayout(activity);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setGravity(Gravity.CENTER);
        card.setMinimumHeight(activity.dp(74));
        card.setPadding(activity.dp(10), activity.dp(10), activity.dp(10), activity.dp(10));
        card.setClickable(true);
        card.setFocusable(true);

        TextView badge = new TextView(activity);
        badge.setTextSize(10.5f);
        badge.setTypeface(null, android.graphics.Typeface.BOLD);
        badge.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams bParams = new LinearLayout.LayoutParams(activity.dp(20), activity.dp(20));
        bParams.bottomMargin = activity.dp(4);
        card.addView(badge, bParams);

        TextView label = new TextView(activity);
        label.setText(value);
        label.setTextSize(textSize);
        label.setGravity(Gravity.CENTER);
        card.addView(label, new LinearLayout.LayoutParams(-1, -2));

        badges[index] = badge;
        labels[index] = label;
        return card;
    }
}
