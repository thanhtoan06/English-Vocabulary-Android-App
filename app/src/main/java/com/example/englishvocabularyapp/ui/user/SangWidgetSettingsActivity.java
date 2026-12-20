package com.example.englishvocabularyapp.ui.user;

import android.appwidget.AppWidgetManager;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import com.example.englishvocabularyapp.R;
import com.example.englishvocabularyapp.catalog.CatalogRepository;
import com.example.englishvocabularyapp.catalog.LearningCatalog;
import com.example.englishvocabularyapp.catalog.WordContent;
import com.example.englishvocabularyapp.utils.FirebaseManager;

public class SangWidgetSettingsActivity extends SangActivity {
    private AppWidgetManager manager;
    private TextView word, ipa, meaning, installed;
    private View refresh;
    private String previewId = "";

    @Override int activeTab() { return R.id.nav_profile; }

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        String uid = FirebaseManager.getInstance().getCurrentUid();
        if (uid == null) { finish(); return; }
        manager = AppWidgetManager.getInstance(this);
        screen(getString(R.string.widget_title));
        LinearLayout preview = section(getString(R.string.sang_widget_preview), R.color.primary_light);
        View widget = getLayoutInflater().inflate(R.layout.widget_sang_word, preview, false);
        preview.addView(widget, new LinearLayout.LayoutParams(dp(144), -2));
        word = widget.findViewById(R.id.widgetWord);
        ipa = widget.findViewById(R.id.widgetIpa);
        meaning = widget.findViewById(R.id.widgetMeaning);
        refresh = widget.findViewById(R.id.widgetRefresh);
        refresh.setOnClickListener(view -> renderPreview(CatalogRepository.current(), true));

        LinearLayout setup = section(getString(R.string.sang_widget_add), R.color.secondary_light, R.drawable.art_book);
        installed = text(setup, "");
        if (canPinWidget()) button(setup, getString(R.string.sang_widget_add), true, this::pinWidget);
        text(setup, getString(R.string.sang_widget_manual_steps));
        updateInstalled();

        LearningCatalog current = CatalogRepository.current();
        if (current != null) {
            renderPreview(current, false);
        } else {
            word.setText(R.string.sang_widget_loading);
            refresh.setEnabled(false);
            new CatalogRepository(this).load(false).addOnCompleteListener(this, result -> {
                if (!uid.equals(FirebaseManager.getInstance().getCurrentUid()) || isFinishing()) return;
                renderPreview(result.isSuccessful() ? result.getResult().catalog : null, false);
            });
        }
    }

    @Override protected void onResume() {
        super.onResume();
        if (installed != null) updateInstalled();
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

    private void renderPreview(LearningCatalog catalog, boolean change) {
        previewId = SangWordWidget.previewWordId(this, catalog, previewId, change);
        LearningCatalog.Entry entry = catalog == null ? null : catalog.words.get(previewId);
        word.setText(entry == null ? getString(R.string.sang_widget_no_words) : entry.word);
        ipa.setText(entry == null ? "" : entry.ipa);
        ipa.setVisibility(entry == null || entry.ipa.isEmpty() ? View.GONE : View.VISIBLE);
        meaning.setText(entry == null ? "" : WordContent.meanings(entry.meaning));
        refresh.setEnabled(catalog != null && catalog.words.size() > 1);
    }
}
