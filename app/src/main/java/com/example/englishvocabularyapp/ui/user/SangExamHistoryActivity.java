package com.example.englishvocabularyapp.ui.user;

import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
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
import com.google.android.material.textfield.TextInputLayout;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.DateFormat;
import java.util.Date;

public class SangExamHistoryActivity extends SangActivity {
    private JSONArray history;
    private int selected = -1;
    private String historyQuery = "";
    private String uid;
    private LearningData data;
    private final Runnable refresh = () -> {
        if (selected < 0 && uid != null) {
            history = SangExamActivity.history(this, uid);
            showHistory();
        }
    };

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        uid = FirebaseManager.getInstance().getCurrentUid();
        if (uid == null) { finish(); return; }
        data = LearningData.get(this);
        history = SangExamActivity.history(this, uid);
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
        screen(getString(R.string.sang_exam_history_title));
        if (history.length() == 0) {
            MaterialCardView emptyCard = new MaterialCardView(this);
            emptyCard.setCardBackgroundColor(getColor(R.color.surface));
            emptyCard.setStrokeColor(getColor(R.color.border));
            emptyCard.setStrokeWidth(dp(1));
            emptyCard.setRadius(dp(20));
            emptyCard.setCardElevation(0f);

            LinearLayout empty = new LinearLayout(this);
            empty.setOrientation(LinearLayout.VERTICAL);
            empty.setGravity(Gravity.CENTER_HORIZONTAL);
            empty.setPadding(dp(20), dp(28), dp(20), dp(24));

            ImageView art = new ImageView(this);
            art.setImageResource(R.drawable.art_exam);
            art.setImportantForAccessibility(android.view.View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            empty.addView(art, new LinearLayout.LayoutParams(dp(92), dp(92)));

            TextView emptyTitle = new TextView(this);
            emptyTitle.setText(getString(R.string.sang_exam_empty_history_title));
            emptyTitle.setTextSize(17);
            emptyTitle.setTypeface(null, Typeface.BOLD);
            emptyTitle.setTextColor(getColor(R.color.text_primary));
            LinearLayout.LayoutParams tParams = new LinearLayout.LayoutParams(-2, -2);
            tParams.topMargin = dp(12);
            empty.addView(emptyTitle, tParams);

            TextView emptyDesc = new TextView(this);
            emptyDesc.setText(getString(R.string.sang_exam_empty_history_description));
            emptyDesc.setTextSize(13.5f);
            emptyDesc.setGravity(Gravity.CENTER);
            emptyDesc.setTextColor(getColor(R.color.text_secondary));
            LinearLayout.LayoutParams dParams = new LinearLayout.LayoutParams(-1, -2);
            dParams.topMargin = dp(6);
            empty.addView(emptyDesc, dParams);

            MaterialButton startBtn = new MaterialButton(this);
            startBtn.setText(getString(R.string.mock_test));
            startBtn.setAllCaps(false);
            startBtn.setTextSize(14.5f);
            startBtn.setTypeface(null, Typeface.BOLD);
            startBtn.setTextColor(getColor(R.color.white));
            startBtn.setBackgroundTintList(android.content.res.ColorStateList.valueOf(0xFF3453C6));
            startBtn.setCornerRadius(dp(14));
            startBtn.setInsetTop(0);
            startBtn.setInsetBottom(0);
            startBtn.setOnClickListener(v -> open(SangExamActivity.class));
            LinearLayout.LayoutParams bParams = new LinearLayout.LayoutParams(-1, dp(48));
            bParams.topMargin = dp(18);
            empty.addView(startBtn, bParams);

            emptyCard.addView(empty, new ViewGroup.LayoutParams(-1, -2));
            body.addView(emptyCard, new LinearLayout.LayoutParams(-1, -2));
            return;
        }

        TextInputLayout searchLayout = new TextInputLayout(
                new androidx.appcompat.view.ContextThemeWrapper(this, R.style.AppInput));
        searchLayout.setBoxBackgroundMode(TextInputLayout.BOX_BACKGROUND_OUTLINE);
        searchLayout.setBoxBackgroundColor(0xFFF6F8FC);
        searchLayout.setBoxCornerRadii(dp(14), dp(14), dp(14), dp(14));
        searchLayout.setStartIconDrawable(R.drawable.ic_catalog_search);
        searchLayout.setStartIconTintList(android.content.res.ColorStateList.valueOf(0xFF66748D));
        searchLayout.setEndIconMode(TextInputLayout.END_ICON_CLEAR_TEXT);
        searchLayout.setHint("Tìm tên bài kiểm tra");
        TextInputEditText search = new TextInputEditText(searchLayout.getContext());
        search.setSingleLine(true);
        search.setTextSize(14);
        search.setText(historyQuery);
        searchLayout.addView(search, new LinearLayout.LayoutParams(-1, -2));
        LinearLayout.LayoutParams searchParams = new LinearLayout.LayoutParams(-1, -2);
        searchParams.bottomMargin = dp(12);
        body.addView(searchLayout, searchParams);

        LinearLayout cardsContainer = new LinearLayout(this);
        cardsContainer.setOrientation(LinearLayout.VERTICAL);
        body.addView(cardsContainer, new LinearLayout.LayoutParams(-1, -2));

        TextView heading = new TextView(this);
        heading.setTextSize(15);
        heading.setTypeface(null, Typeface.BOLD);
        heading.setTextColor(getColor(R.color.text_primary));
        LinearLayout.LayoutParams headingParams = new LinearLayout.LayoutParams(-1, -2);
        headingParams.bottomMargin = dp(10);
        cardsContainer.addView(heading, headingParams);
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
        int firstCard = heading == null ? 0 : container.indexOfChild(heading) + 1;
        while (container.getChildCount() > firstCard) container.removeViewAt(firstCard);

        int shown = 0;
        String query = historyQuery == null ? "" : historyQuery.trim().toLowerCase(java.util.Locale.ROOT);
        for (int i = history.length() - 1; i >= 0; i--) {
            JSONObject record = history.optJSONObject(i);
            if (record == null) continue;
            String name = record.optString("name");
            if (name == null || name.trim().isEmpty()) name = record.optString("mode");
            String searchable = (name == null ? "" : name).toLowerCase(java.util.Locale.ROOT);
            if (!query.isEmpty() && !searchable.contains(query)) continue;
            shown++;
            final int position = i;
            int percent = record.optInt("percent", -1);
            String date = DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT)
                    .format(new Date(record.optLong("time")));

            int accent = percent >= 80 ? 0xFF087960 : percent >= 50 ? 0xFF3453C6 : 0xFFBC3045;
            int bg = percent >= 80 ? 0xFFE8F7F2 : percent >= 50 ? 0xFFEDF2FF : 0xFFFFE9EF;
            int stroke = percent >= 80 ? 0xFFC6E8DC : percent >= 50 ? 0xFFD6E0FA : 0xFFF5CBD2;

            MaterialCardView card = new MaterialCardView(this);
            card.setCardBackgroundColor(getColor(R.color.surface));
            card.setStrokeColor(getColor(R.color.border));
            card.setStrokeWidth(dp(1));
            card.setRadius(dp(18));
            card.setCardElevation(0f);
            card.setClickable(true);
            card.setFocusable(true);
            card.setOnClickListener(v -> showRecord(position, record));

            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(14), dp(14), dp(14), dp(14));

            ImageView examIcon = new ImageView(this);
            examIcon.setImageResource(R.drawable.ic_assignment);
            examIcon.setScaleType(android.widget.ImageView.ScaleType.CENTER_INSIDE);
            examIcon.setPadding(dp(12), dp(12), dp(12), dp(12));
            examIcon.setImageTintList(android.content.res.ColorStateList.valueOf(accent));
            examIcon.setBackground(pill(bg, stroke, 12));
            examIcon.setImportantForAccessibility(android.view.View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            row.addView(examIcon, new LinearLayout.LayoutParams(dp(64), dp(56)));

            LinearLayout texts = new LinearLayout(this);
            texts.setOrientation(LinearLayout.VERTICAL);
            LinearLayout.LayoutParams textsParams = new LinearLayout.LayoutParams(0, -2, 1);
            textsParams.setMarginStart(dp(12));
            textsParams.setMarginEnd(dp(10));

            TextView scoreTv = new TextView(this);
            scoreTv.setText(record.optString("score"));
            scoreTv.setTextSize(16);
            scoreTv.setTypeface(null, Typeface.BOLD);
            scoreTv.setTextColor(getColor(R.color.text_primary));
            texts.addView(scoreTv, new LinearLayout.LayoutParams(-1, -2));

            String title = record.optString("name");
            if (title == null || title.trim().isEmpty()) title = record.optString("mode");
            if (title != null && !title.trim().isEmpty()) {
                TextView nameTv = new TextView(this);
                nameTv.setText(title);
                nameTv.setTextSize(12.5f);
                nameTv.setTypeface(null, Typeface.BOLD);
                nameTv.setTextColor(accent);
                LinearLayout.LayoutParams nameParams = new LinearLayout.LayoutParams(-1, -2);
                nameParams.topMargin = dp(4);
                texts.addView(nameTv, nameParams);
            }

            int threshold = record.optInt("threshold", 80);
            boolean passed = record.optBoolean("passed",
                    percent >= threshold);
            TextView statusTv = new TextView(this);
            statusTv.setText(passed ? "Đạt" : "Chưa đạt");
            statusTv.setTextSize(11.5f);
            statusTv.setTypeface(null, Typeface.BOLD);
            statusTv.setTextColor(passed ? 0xFF087960 : 0xFFBC3045);
            statusTv.setBackground(pill(passed ? 0xFFE8F7F2 : 0xFFFFE9EF,
                    passed ? 0xFFC6E8DC : 0xFFF5CBD2, 10));
            statusTv.setPadding(dp(8), dp(3), dp(8), dp(3));
            LinearLayout.LayoutParams statusParams = new LinearLayout.LayoutParams(-2, -2);
            statusParams.topMargin = dp(4);
            texts.addView(statusTv, statusParams);

            TextView metaTv = new TextView(this);
            metaTv.setText(date);
            metaTv.setTextSize(12);
            metaTv.setTextColor(getColor(R.color.text_secondary));
            LinearLayout.LayoutParams metaParams = new LinearLayout.LayoutParams(-1, -2);
            metaParams.topMargin = dp(3);
            texts.addView(metaTv, metaParams);
            row.addView(texts, textsParams);

            if (record.optLong("time", -1L) > 0L) {
                MaterialButton retryBtn = new MaterialButton(this);
                retryBtn.setText(getString(R.string.sang_exam_retry));
                retryBtn.setAllCaps(false);
                retryBtn.setTextSize(12);
                retryBtn.setTypeface(null, Typeface.BOLD);
                retryBtn.setTextColor(0xFF3453C6);
                retryBtn.setBackgroundTintList(android.content.res.ColorStateList.valueOf(0xFFEDF2FF));
                retryBtn.setStrokeColor(android.content.res.ColorStateList.valueOf(0xFFD6E0FA));
                retryBtn.setStrokeWidth(dp(1));
                retryBtn.setCornerRadius(dp(12));
                retryBtn.setInsetTop(0);
                retryBtn.setInsetBottom(0);
                retryBtn.setMinWidth(dp(72));
                retryBtn.setMinimumWidth(dp(72));
                retryBtn.setPadding(dp(8), 0, dp(8), 0);
                retryBtn.setOnClickListener(v -> launchRetry(record));
                row.addView(retryBtn, new LinearLayout.LayoutParams(dp(72), dp(40)));
            }

            card.addView(row, new ViewGroup.LayoutParams(-1, -2));
            LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(-1, -2);
            cardParams.bottomMargin = dp(10);
            container.addView(card, cardParams);
        }
        heading.setText(query.isEmpty()
                ? getString(R.string.sang_exam_history_count, history.length())
                : "Tìm thấy " + shown + " bài kiểm tra");
        if (shown == 0) {
            TextView emptySearch = new TextView(this);
            emptySearch.setText("Không tìm thấy bài kiểm tra phù hợp.");
            emptySearch.setTextSize(13.5f);
            emptySearch.setTextColor(getColor(R.color.text_secondary));
            emptySearch.setGravity(Gravity.CENTER);
            emptySearch.setPadding(dp(16), dp(24), dp(16), dp(24));
            container.addView(emptySearch, new LinearLayout.LayoutParams(-1, -2));
        }
    }

    private void showRecord(int position, JSONObject record) {
        selected = position;
        screen(getString(R.string.sang_exam_answer_detail_title));

        MaterialCardView summary = new MaterialCardView(this);
        summary.setCardBackgroundColor(getColor(R.color.surface));
        summary.setStrokeColor(getColor(R.color.border));
        summary.setStrokeWidth(dp(1));
        summary.setRadius(dp(20));
        summary.setCardElevation(0f);

        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.HORIZONTAL);
        content.setGravity(Gravity.CENTER_VERTICAL);
        content.setPadding(dp(16), dp(16), dp(16), dp(16));

        int percent = record.optInt("percent", -1);
        int accent = percent >= 80 ? 0xFF087960 : percent >= 50 ? 0xFF3453C6 : 0xFFBC3045;
        int bg = percent >= 80 ? 0xFFE8F7F2 : percent >= 50 ? 0xFFEDF2FF : 0xFFFFE9EF;
        int stroke = percent >= 80 ? 0xFFC6E8DC : percent >= 50 ? 0xFFD6E0FA : 0xFFF5CBD2;

        ImageView examIcon = new ImageView(this);
        examIcon.setImageResource(R.drawable.ic_assignment);
        examIcon.setScaleType(android.widget.ImageView.ScaleType.CENTER_INSIDE);
        examIcon.setPadding(dp(12), dp(12), dp(12), dp(12));
        examIcon.setImageTintList(android.content.res.ColorStateList.valueOf(accent));
        examIcon.setBackground(pill(bg, stroke, 12));
        examIcon.setImportantForAccessibility(android.view.View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        content.addView(examIcon, new LinearLayout.LayoutParams(dp(64), dp(56)));

        LinearLayout textContent = new LinearLayout(this);
        textContent.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams textParams = new LinearLayout.LayoutParams(0, -2, 1);
        textParams.setMarginStart(dp(12));

        TextView score = new TextView(this);
        score.setText(record.optString("score"));
        score.setTextSize(16);
        score.setTypeface(null, Typeface.BOLD);
        score.setTextColor(getColor(R.color.text_primary));
        textContent.addView(score, new LinearLayout.LayoutParams(-1, -2));

        String mode = record.optString("name");
        if (mode == null || mode.trim().isEmpty()) mode = record.optString("mode");
        if (getString(R.string.sang_exam_legacy_training_title).equals(mode)) {
            mode = getString(R.string.sang_training_exam_title);
        }
        if (!mode.isEmpty()) {
            TextView modeTv = new TextView(this);
            modeTv.setText(mode);
            modeTv.setTextSize(12.5f);
            modeTv.setTypeface(null, Typeface.BOLD);
            modeTv.setTextColor(accent);
            LinearLayout.LayoutParams modeParams = new LinearLayout.LayoutParams(-1, -2);
            modeParams.topMargin = dp(4);
            textContent.addView(modeTv, modeParams);
        }

        String date = DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT)
                .format(new Date(record.optLong("time")));
        TextView meta = new TextView(this);
        meta.setText(date);
        meta.setTextSize(12.5f);
        meta.setTextColor(getColor(R.color.text_secondary));
        LinearLayout.LayoutParams metaParams = new LinearLayout.LayoutParams(-1, -2);
        metaParams.topMargin = dp(3);
        textContent.addView(meta, metaParams);
        content.addView(textContent, textParams);

        summary.addView(content, new ViewGroup.LayoutParams(-1, -2));
        LinearLayout.LayoutParams summaryParams = new LinearLayout.LayoutParams(-1, -2);
        summaryParams.bottomMargin = dp(12);
        body.addView(summary, summaryParams);

        int threshold = record.optInt("threshold", 80);
        boolean passed = record.optBoolean("passed", percent >= threshold);
        TextView status = new TextView(this);
        status.setText((passed ? "Đạt" : "Chưa đạt") + " · mức yêu cầu " + threshold + "%");
        status.setTextSize(12.5f);
        status.setTypeface(null, Typeface.BOLD);
        status.setTextColor(passed ? 0xFF087960 : 0xFFBC3045);
        status.setGravity(Gravity.CENTER);
        status.setBackground(pill(passed ? 0xFFE8F7F2 : 0xFFFFE9EF,
                passed ? 0xFFC6E8DC : 0xFFF5CBD2, 12));
        status.setPadding(dp(12), dp(8), dp(12), dp(8));
        LinearLayout.LayoutParams statusParams = new LinearLayout.LayoutParams(-1, -2);
        statusParams.bottomMargin = dp(12);
        body.addView(status, statusParams);

        if (record.optLong("time", -1L) > 0L) {
            MaterialButton retryBtn = new MaterialButton(this);
            retryBtn.setText(getString(R.string.sang_exam_retry));
            retryBtn.setAllCaps(false);
            retryBtn.setTextSize(14.5f);
            retryBtn.setTypeface(null, Typeface.BOLD);
            retryBtn.setTextColor(getColor(R.color.white));
            retryBtn.setBackgroundTintList(android.content.res.ColorStateList.valueOf(0xFF3453C6));
            retryBtn.setCornerRadius(dp(14));
            retryBtn.setInsetTop(0);
            retryBtn.setInsetBottom(0);
            retryBtn.setIcon(getDrawable(R.drawable.ic_assignment));
            retryBtn.setIconTint(android.content.res.ColorStateList.valueOf(getColor(R.color.white)));
            retryBtn.setIconGravity(com.google.android.material.button.MaterialButton.ICON_GRAVITY_TEXT_START);
            retryBtn.setIconPadding(dp(8));
            retryBtn.setOnClickListener(v -> launchRetry(record));
            LinearLayout.LayoutParams retryParams = new LinearLayout.LayoutParams(-1, dp(48));
            retryParams.bottomMargin = dp(12);
            body.addView(retryBtn, retryParams);
        }

        SangExamReview.render(this, record.optJSONArray("rows"));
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
            startActivity(SangExamActivity.intentRetry(this, time, practice, name, threshold));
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
