package com.example.englishvocabularyapp.ui.user;

import android.appwidget.AppWidgetManager;
import android.content.res.Resources;
import android.os.Build;
import android.os.Bundle;
import android.util.Log;
import android.view.Gravity;
import android.view.InflateException;
import android.view.View;
import android.widget.FrameLayout;

import com.example.englishvocabularyapp.R;
import com.example.englishvocabularyapp.catalog.CatalogRepository;
import com.example.englishvocabularyapp.catalog.LearningCatalog;
import com.example.englishvocabularyapp.catalog.WordContent;
import com.example.englishvocabularyapp.databinding.ContentWidgetSettingsBinding;
import com.example.englishvocabularyapp.utils.FirebaseManager;

public class WordWidgetSettingsActivity extends LearningSectionActivity {
    private AppWidgetManager manager;
    private ContentWidgetSettingsBinding binding;
    private LearningCatalog catalog;
    private String uid;
    private boolean loading;

    @Override int activeTab() { return R.id.nav_profile; }

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        uid = FirebaseManager.getInstance().getCurrentUid();
        if (uid == null) { finish(); return; }
        manager = AppWidgetManager.getInstance(this);
        screen(getString(R.string.widget_title));

        binding = ContentWidgetSettingsBinding.inflate(getLayoutInflater(), body, true);
        binding.widgetThemes.check(WordOfDayWidget.palette(this).option);
        binding.widgetThemes.setOnCheckedChangeListener((group, checkedId) -> {
            WordOfDayWidget.selectPalette(this, checkedId);
            renderPreview();
        });
        binding.widgetSizes.setOnCheckedChangeListener((group, checkedId) -> renderPreview());
        binding.widgetPreview.addOnLayoutChangeListener((v, l, t, r, b, oldL, oldT, oldR, oldB) -> {
            if (r - l != oldR - oldL) v.post(this::renderPreview);
        });
        boolean canPin = canPinWidget();
        binding.addWidget.setVisibility(canPin ? View.VISIBLE : View.GONE);
        binding.addWidget.setOnClickListener(view -> pinWidget());
        binding.manualSteps.setVisibility(canPin ? View.GONE : View.VISIBLE);

        catalog = CatalogRepository.current();
        loading = catalog == null;
        if (loading) {
            new CatalogRepository(this).load(false).addOnCompleteListener(this, result -> {
                if (!uid.equals(FirebaseManager.getInstance().getCurrentUid()) || isFinishing()) return;
                loading = false;
                catalog = result.isSuccessful() ? result.getResult().catalog : null;
                renderPreview();
            });
        }
    }

    @Override protected void onResume() {
        super.onResume();
        if (binding == null) return;
        if (!uid.equals(FirebaseManager.getInstance().getCurrentUid())) {
            finish();
            return;
        }
        int[] ids = manager == null ? null : manager.getAppWidgetIds(WordOfDayWidget.component(this));
        int count = ids == null ? 0 : ids.length;
        binding.installed.setText(count == 0 ? getString(R.string.word_widget_not_installed)
                : getString(R.string.word_widget_installed, count));
        renderPreview();
    }

    private void renderPreview() {
        if (isFinishing() || isDestroyed()) return;
        FrameLayout frame = binding.widgetPreview;
        int available = frame.getWidth() - frame.getPaddingLeft() - frame.getPaddingRight();
        if (available <= 0) return;
        int selected = binding.widgetSizes.getCheckedRadioButtonId();
        boolean small = selected == R.id.sizeSmall;
        boolean large = selected == R.id.sizeLarge;
        int width = Math.min(available, dp(small ? 164 : 360));
        int height = dp(large ? 180 : 86);
        binding.previewHint.setText(large ? R.string.widget_hint_large
                : small ? R.string.widget_hint_small : R.string.widget_hint_medium);

        LearningCatalog.Entry entry = catalog == null ? null
                : catalog.words.get(WordOfDayWidget.dailyWordId(catalog));
        String placeholder = getString(loading ? R.string.word_widget_loading : R.string.word_widget_no_words);
        float density = getResources().getDisplayMetrics().density;
        int widthDp = Math.round(width / density);
        frame.removeAllViews();
        try {
            View preview = WordOfDayWidget.buildPreview(frame, small ? widthDp : Math.max(220, widthDp),
                    Math.round(height / density), entry == null ? placeholder : entry.word,
                    entry == null ? "" : entry.ipa, entry == null ? "" : WordContent.summary(entry.meaning));
            preview.setElevation(dp(6));
            frame.addView(preview, new FrameLayout.LayoutParams(width, height, Gravity.CENTER));
        } catch (InflateException | Resources.NotFoundException error) {
            Log.e("WidgetSettings", "Unable to inflate widget preview", error);
            binding.previewHint.setText(R.string.widget_preview_unavailable);
        }
    }

    private boolean canPinWidget() {
        return Build.VERSION.SDK_INT >= 26 && manager != null && manager.isRequestPinAppWidgetSupported();
    }

    private void pinWidget() {
        if (canPinWidget() && manager.requestPinAppWidget(WordOfDayWidget.component(this), null, null)) {
            message(getString(R.string.word_widget_confirm));
        } else {
            binding.manualSteps.setVisibility(View.VISIBLE);
            message(getString(R.string.word_widget_manual_steps));
        }
    }
}
