package com.example.englishvocabularyapp.ui.user;

import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.activity.OnBackPressedCallback;

import com.example.englishvocabularyapp.R;
import com.example.englishvocabularyapp.utils.FirebaseManager;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.DateFormat;
import java.util.Date;

public class ExamHistoryActivity extends LearningSectionActivity {
    private JSONArray history;
    private int selected = -1;
    private String historyQuery = "";
    private String uid;
    private LearningData data;
    private final Runnable refresh = () -> {
        if (selected < 0 && uid != null) {
            history = ExamHistory.load(this, uid);
            showHistory();
        }
    };

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        uid = FirebaseManager.getInstance().getCurrentUid();
        if (uid == null) { finish(); return; }
        data = LearningData.get(this);
        history = ExamHistory.load(this, uid);
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override public void handleOnBackPressed() {
                if (selected >= 0) showHistory(); else finish();
            }
        });
        int saved = state == null ? -1 : state.getInt("record", -1);
        JSONObject record = history.optJSONObject(saved);
        if (record == null) showHistory(); else showRecord(saved, record);
    }

    @Override protected void onResume() {
        super.onResume();
        if (data != null) data.observe(refresh);
    }

    @Override protected void onPause() {
        if (data != null) data.remove(refresh);
        super.onPause();
    }

    private void showHistory() {
        selected = -1;
        screen(getString(R.string.exam_history_title), R.layout.activity_exam_history);
        if (history.length() == 0) {
            body.findViewById(R.id.emptyHistory).setVisibility(View.VISIBLE);
            body.findViewById(R.id.startExam).setOnClickListener(view -> open(VocabularyExamActivity.class));
            return;
        }

        body.findViewById(R.id.historySearchBox).setVisibility(View.VISIBLE);
        TextInputEditText search = body.findViewById(R.id.historySearch);
        search.setText(historyQuery);
        LinearLayout cardsContainer = body.findViewById(R.id.historyCards);
        cardsContainer.setVisibility(View.VISIBLE);
        TextView heading = cardsContainer.findViewById(R.id.historyCount);
        renderHistoryCards(cardsContainer, heading);

        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                historyQuery = s.toString();
                renderHistoryCards(cardsContainer, heading);
            }
            @Override public void afterTextChanged(Editable s) {}
        });
    }

    private void renderHistoryCards(LinearLayout container, TextView heading) {
        int firstCard = container.indexOfChild(heading) + 1;
        while (container.getChildCount() > firstCard) container.removeViewAt(firstCard);

        int shown = 0;
        String query = historyQuery == null ? "" : historyQuery.trim().toLowerCase(java.util.Locale.ROOT);
        for (int i = history.length() - 1; i >= 0; i--) {
            JSONObject record = history.optJSONObject(i);
            if (record == null) continue;
            String name = recordName(record);
            String searchable = (name == null ? "" : name).toLowerCase(java.util.Locale.ROOT);
            if (!query.isEmpty() && !searchable.contains(query)) continue;
            shown++;
            final int position = i;
            MaterialCardView card = (MaterialCardView) getLayoutInflater()
                    .inflate(R.layout.item_learning_action, container, false);
            bindRecordCard(card, record, false);
            card.setOnClickListener(view -> showRecord(position, record));
            container.addView(card);
        }
        heading.setText(query.isEmpty()
                ? getString(R.string.exam_history_count, history.length())
                : getString(R.string.exam_history_results_found, shown));
        body.findViewById(R.id.emptySearch).setVisibility(shown == 0 ? View.VISIBLE : View.GONE);
    }

    private void showRecord(int position, JSONObject record) {
        selected = position;
        screen(getString(R.string.exam_answer_detail_title), R.layout.activity_exam_history);
        MaterialCardView summary = body.findViewById(R.id.recordSummary);
        bindRecordCard(summary, record, true);
        summary.setVisibility(View.VISIBLE);

        int threshold = record.optInt("threshold", 80);
        boolean passed = record.optBoolean("passed", record.optInt("percent", -1) >= threshold);
        TextView status = body.findViewById(R.id.recordStatus);
        status.setText(getString(R.string.exam_result_status,
                getString(passed ? R.string.exam_result_passed : R.string.exam_result_not_passed),
                threshold + "%"));
        styleOutcome(status, passed, 12);
        status.setVisibility(View.VISIBLE);

        if (record.optLong("time", -1L) > 0L) {
            MaterialButton retry = body.findViewById(R.id.recordRetry);
            retry.setVisibility(View.VISIBLE);
            retry.setOnClickListener(view -> launchRetry(record));
        }
        body.removeView(body.findViewById(R.id.answerPreview));
        ExamAnswerReview.render(this, record.optJSONArray("rows"));
    }

    private void bindRecordCard(MaterialCardView card, JSONObject record, boolean detail) {
        int percent = record.optInt("percent", -1);
        int accent = percent >= 80 ? 0xFF087960 : percent >= 50 ? 0xFF3453C6 : 0xFFBC3045;
        int background = percent >= 80 ? 0xFFE8F7F2 : percent >= 50 ? 0xFFEDF2FF : 0xFFFFE9EF;
        int stroke = percent >= 80 ? 0xFFC6E8DC : percent >= 50 ? 0xFFD6E0FA : 0xFFF5CBD2;
        ImageView icon = card.findViewById(R.id.historyIcon);
        icon.setImageTintList(android.content.res.ColorStateList.valueOf(accent));
        icon.setBackground(pill(background, stroke, 12));

        TextView score = card.findViewById(R.id.historyScore);
        score.setText(record.optString("score"));
        String name = recordName(record);
        if (detail && getString(R.string.exam_legacy_training_title).equals(name)) {
            name = getString(R.string.exam_training_exam_title);
        }
        TextView title = card.findViewById(R.id.historyName);
        title.setText(name);
        title.setTextColor(accent);
        title.setVisibility((detail ? name.isEmpty() : name.trim().isEmpty()) ? View.GONE : View.VISIBLE);

        TextView date = card.findViewById(R.id.historyDate);
        date.setText(DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT)
                .format(new Date(record.optLong("time"))));

        TextView outcome = card.findViewById(R.id.historyOutcome);
        MaterialButton retry = card.findViewById(R.id.historyRetry);
        if (detail) {
            card.setClickable(false);
            card.setFocusable(false);
            card.setRadius(dp(20));
            View row = card.findViewById(R.id.historyCardRow);
            row.setPadding(dp(16), dp(16), dp(16), dp(16));
            View texts = card.findViewById(R.id.historyText);
            LinearLayout.LayoutParams params = (LinearLayout.LayoutParams) texts.getLayoutParams();
            params.setMarginEnd(0);
            texts.setLayoutParams(params);
            date.setTextSize(12.5f);
            outcome.setVisibility(View.GONE);
            retry.setVisibility(View.GONE);
            return;
        }

        boolean passed = record.optBoolean("passed", percent >= record.optInt("threshold", 80));
        outcome.setText(passed ? R.string.exam_result_passed : R.string.exam_result_not_passed);
        styleOutcome(outcome, passed, 10);
        if (record.optLong("time", -1L) > 0L) {
            retry.setOnClickListener(view -> launchRetry(record));
        } else {
            retry.setVisibility(View.GONE);
        }
    }

    private static String recordName(JSONObject record) {
        String name = record.optString("name");
        return name == null || name.trim().isEmpty() ? record.optString("mode") : name;
    }

    private void styleOutcome(TextView status, boolean passed, int radius) {
        status.setTextColor(passed ? 0xFF087960 : 0xFFBC3045);
        status.setBackground(pill(passed ? 0xFFE8F7F2 : 0xFFFFE9EF,
                passed ? 0xFFC6E8DC : 0xFFF5CBD2, radius));
    }

    private void launchRetry(JSONObject record) {
        boolean practice = record.optBoolean("practice", false);
        String name = record.optString("name");
        int threshold = record.optInt("threshold", 80);
        long time = record.optLong("time", -1L);
        if (time <= 0L) return;
        View content = getLayoutInflater().inflate(R.layout.dialog_exam_retry, null);
        androidx.appcompat.app.AlertDialog dialog = new MaterialAlertDialogBuilder(this)
                .setView(content)
                .create();
        content.findViewById(R.id.examRetryCancel).setOnClickListener(v -> dialog.dismiss());
        content.findViewById(R.id.examRetryConfirm).setOnClickListener(v -> {
            dialog.dismiss();
            startActivity(VocabularyExamActivity.intentRetry(this, time, practice, name, threshold));
            finish();
        });
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(
                    new android.graphics.drawable.ColorDrawable(android.graphics.Color.TRANSPARENT));
        }
        dialog.show();
    }

    private GradientDrawable pill(int fill, int stroke, int radiusDp) {
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(fill);
        bg.setCornerRadius(dp(radiusDp));
        bg.setStroke(dp(1), stroke);
        return bg;
    }

    @Override protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putInt("record", selected);
    }
}
