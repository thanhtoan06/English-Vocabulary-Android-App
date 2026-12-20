package com.example.englishvocabularyapp.ui.user;

import android.appwidget.AppWidgetManager;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import com.example.englishvocabularyapp.R;
import com.example.englishvocabularyapp.catalog.CatalogRepository;
import com.example.englishvocabularyapp.catalog.LearningCatalog;
import com.example.englishvocabularyapp.catalog.WordContent;
import com.example.englishvocabularyapp.utils.FirebaseManager;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class SangWidgetSettingsActivity extends SangActivity {
    private AppWidgetManager manager;
    private String uid;
    private TextView installed;
    private final List<View> previewViews = new ArrayList<>();

    @Override int activeTab() { return R.id.nav_profile; }

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        uid = FirebaseManager.getInstance().getCurrentUid();
        if (uid == null) { finish(); return; }
        manager = AppWidgetManager.getInstance(this);
        screen(getString(R.string.widget_title));

        LinearLayout preview = section(getString(R.string.sang_widget_preview), R.color.surface);
        text(preview, "Chỉ 1 widget duy nhất — kéo lớn hoặc thu nhỏ trên màn hình chính để tự đổi lượng thông tin hiển thị.");

        addPreviewItem(preview, "Cỡ lớn · 4×2 (Từ vựng + Tiến độ + Chuỗi)",
                R.layout.widget_sang_word_large, -1, 184);
        addPreviewItem(preview, "Cỡ vừa · 4×1 (Từ vựng + Chuỗi)",
                R.layout.widget_sang_word_medium, -1, 90);
        addPreviewItem(preview, "Cỡ nhỏ · 2×1 (Từ vựng hôm nay)",
                R.layout.widget_sang_word, 200, 96);

        LinearLayout setup = section(getString(R.string.sang_widget_add), R.color.surface, R.drawable.art_book);
        installed = text(setup, "");
        if (canPinWidget()) button(setup, getString(R.string.sang_widget_add), true, this::pinWidget);
        text(setup, getString(R.string.sang_widget_manual_steps));
        updateInstalled();

        LearningCatalog current = CatalogRepository.current();
        if (current != null) {
            renderAllPreviews(current);
        } else {
            for (View v : previewViews) {
                TextView word = v.findViewById(R.id.widgetWord);
                if (word != null) word.setText(R.string.sang_widget_loading);
            }
            new CatalogRepository(this).load(false).addOnCompleteListener(this, result -> {
                if (!uid.equals(FirebaseManager.getInstance().getCurrentUid()) || isFinishing()) return;
                renderAllPreviews(result.isSuccessful() ? result.getResult().catalog : null);
            });
        }
    }

    private void addPreviewItem(LinearLayout parent, String caption, int layoutRes, int widthDp, int heightDp) {
        TextView label = text(parent, caption);
        label.setTextSize(12);
        label.setTypeface(null, android.graphics.Typeface.BOLD);
        label.setTextColor(getColor(R.color.text_secondary));
        label.setPadding(0, dp(10), 0, dp(6));

        LinearLayout tray = new LinearLayout(this);
        android.graphics.drawable.GradientDrawable trayBg = new android.graphics.drawable.GradientDrawable();
        trayBg.setColor(0xFFEAF0FA);
        trayBg.setCornerRadius(dp(18));
        tray.setBackground(trayBg);
        tray.setPadding(dp(12), dp(12), dp(12), dp(12));
        View widget = getLayoutInflater().inflate(layoutRes, tray, false);
        widget.setElevation(dp(4));
        int width = widthDp < 0 ? -1 : dp(widthDp);
        tray.addView(widget, new LinearLayout.LayoutParams(width, dp(heightDp)));
        parent.addView(tray, new LinearLayout.LayoutParams(-1, -2));
        previewViews.add(widget);

        View wordCard = widget.findViewById(R.id.widgetWordCard);
        if (wordCard != null) {
            wordCard.setOnClickListener(view -> startActivity(DailyVocabularyActivity.intent(this)));
        }
        View openDaily = widget.findViewById(R.id.widgetOpenDaily);
        if (openDaily != null) {
            openDaily.setOnClickListener(view -> startActivity(DailyVocabularyActivity.intent(this)));
        }
        View streakBadge = widget.findViewById(R.id.widgetStreakBadge);
        if (streakBadge != null) {
            streakBadge.setOnClickListener(view -> open(SangProgressActivity.class));
        }
        View progressPanel = widget.findViewById(R.id.widgetProgressPanel);
        if (progressPanel != null) {
            progressPanel.setOnClickListener(view -> open(SangProgressActivity.class));
        }
    }

    @Override protected void onResume() {
        super.onResume();
        if (installed != null) updateInstalled();
        renderStatsOnly();
    }

    private boolean canPinWidget() {
        return Build.VERSION.SDK_INT >= 26 && manager != null && manager.isRequestPinAppWidgetSupported();
    }

    private void pinWidget() {
        if (canPinWidget() && manager.requestPinAppWidget(SangWordWidget.component(this), null, null)) {
            message(getString(R.string.sang_widget_confirm));
        } else {
            message(getString(R.string.sang_widget_manual_steps));
        }
    }

    private void updateInstalled() {
        int count = manager == null ? 0 : manager.getAppWidgetIds(SangWordWidget.component(this)).length;
        installed.setText(count == 0 ? getString(R.string.sang_widget_not_installed)
                : getString(R.string.sang_widget_installed, count));
    }

    private void renderAllPreviews(LearningCatalog catalog) {
        String previewId = SangWordWidget.dailyWordId(catalog);
        LearningCatalog.Entry entry = catalog == null ? null : catalog.words.get(previewId);
        for (View widget : previewViews) {
            TextView word = widget.findViewById(R.id.widgetWord);
            TextView ipa = widget.findViewById(R.id.widgetIpa);
            TextView meaning = widget.findViewById(R.id.widgetMeaning);
            word.setText(entry == null ? getString(R.string.sang_widget_no_words) : entry.word);
            ipa.setText(entry == null ? "" : entry.ipa);
            ipa.setVisibility(entry == null || entry.ipa.isEmpty() ? View.GONE : View.VISIBLE);
            meaning.setText(entry == null ? "" : WordContent.meanings(entry.meaning));
            meaning.setVisibility(entry == null || meaning.getText().length() == 0 ? View.GONE : View.VISIBLE);
        }
        renderStatsOnly();
    }

    private void renderStatsOnly() {
        if (uid == null) return;
        int goal = SangWordWidget.cachedGoal(this, uid);
        double minutes = SangWordWidget.cachedMinutes(this, uid);
        int streak = SangWordWidget.cachedStreak(this, uid);
        int roundedMinutes = (int) Math.round(minutes);
        int progress = goal > 0 ? Math.min(100, (int) Math.round(minutes * 100.0 / goal)) : 0;

        for (int i = 0; i < previewViews.size(); i++) {
            View widget = previewViews.get(i);
            TextView streakText = widget.findViewById(R.id.widgetStreak);
            if (streakText != null) {
                streakText.setText(i == 1 ? String.valueOf(streak) : streak + " ngày");
            }
            TextView progressText = widget.findViewById(R.id.widgetProgressText);
            if (progressText != null) {
                String label = roundedMinutes >= goal && goal > 0
                        ? String.format(Locale.getDefault(), "%d/%d phút · Đạt!", roundedMinutes, goal)
                        : String.format(Locale.getDefault(), "%d / %d phút", roundedMinutes, goal);
                progressText.setText(label);
            }
            ProgressBar bar = widget.findViewById(R.id.widgetProgressBar);
            if (bar != null) bar.setProgress(progress);
        }
    }
}
